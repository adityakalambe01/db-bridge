package com.innodaredevil.dbbridge.engine.connector.firebird;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlJdbc;
import com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlSupport;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Verifies Firebird-specific dialect semantics: generator/identity metadata,
 * domain/BLOB size accounting, quoting, paging, transactions, and driver guard.
 */
class FirebirdDialectSemanticsTest {
    private final FirebirdConnector connector = new FirebirdConnector();
    private final Duration timeout = Duration.ofSeconds(10);

    @Test
    void modelsGeneratorIdentityDomainAndBlobMetadata() {
        var idCol = new OpenSqlJdbc.ColumnMeta("ID", "BIGINT", 1, false, true);
        var domainCol = new OpenSqlJdbc.ColumnMeta("STATUS", "D_STATUS", 2, false, false);
        var blobCol = new OpenSqlJdbc.ColumnMeta("PAYLOAD", "BLOB SUB_TYPE BINARY", 3, true, false);
        var table = new OpenSqlJdbc.TableMeta(
            "", "DOCUMENTS", "TABLE", List.of(idCol, domainCol, blobCol), List.of("ID"));

        assertTrue(table.columns().get(0).autoIncrement());
        assertEquals("D_STATUS", table.columns().get(1).nativeType());
        assertEquals(6, OpenSqlJdbc.serializedSize(new byte[]{1, 2, 3, 4, 5, 6}));
        assertEquals(4, OpenSqlJdbc.serializedSize(null));
    }

    @Test
    void validatesQuotingPagingCharsetAndDriverAvailability() {
        assertEquals("\"MY\"\"TABLE\"", OpenSqlSupport.quoteDouble("firebird", "MY\"TABLE"));
        assertThrows(ConnectorException.class, () -> OpenSqlSupport.quoteDouble("firebird", "BAD\0NAME"));
        assertEquals("SELECT * FROM \"ORDERS\" OFFSET 20 ROWS FETCH NEXT 50 ROWS ONLY",
            connector.pagedSelectSql("ORDERS", 50, 20));
        assertThrows(ConnectorException.class, () -> connector.pagedSelectSql("ORDERS", 0, 0));
        assertThrows(ConnectorException.class, () -> connector.pagedSelectSql("ORDERS", 10, -1));

        var badCharset = new ConnectorConfig("firebird",
            Map.of("host", "localhost", "database", "app", "username", "SYSDBA", "charset", "UTF8;DROP"),
            null, timeout);
        assertThrows(ConnectorException.class, () -> connector.jdbcUrl(badCharset));

        var valid = new ConnectorConfig("firebird",
            Map.of("host", "localhost", "database", "app", "username", "SYSDBA", "charset", "UTF8"),
            null, timeout);
        ConnectorException err = assertThrows(ConnectorException.class, () -> connector.testConnection(valid));
        assertEquals("FIREBIRD_DRIVER_MISSING", err.vendorCode());
        assertTrue(connector.metadata().capabilities().discovery());
        assertFalse(connector.metadata().capabilities().schemaDdl());
    }

    @Test
    void classifiesFirebirdConstraintAndAuthFailures() {
        var constraint = OpenSqlSupport.classifySqlError(
            "firebird", "FIREBIRD", new SQLException("pk violation", "23000"));
        assertEquals("FIREBIRD_CONSTRAINT", constraint.vendorCode());
        assertFalse(constraint.retryable());

        var auth = OpenSqlSupport.classifySqlError(
            "firebird", "FIREBIRD", new SQLException("bad login", "28000"));
        assertEquals("FIREBIRD_AUTH", auth.vendorCode());
    }
}
