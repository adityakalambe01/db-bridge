package com.innodaredevil.dbbridge.engine.connector.oceanbase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Verifies OceanBase MySQL and Oracle compatibility modes independently.
 * Support is never inferred from MySQL wire compatibility.
 */
class OceanBaseModesTest {
    private final OceanBaseConnector connector = new OceanBaseConnector();
    private final Duration timeout = Duration.ofSeconds(10);

    @Test
    void verifiesMysqlModeIndependently() {
        var cfg = new ConnectorConfig("oceanbase",
            Map.of("host", "localhost", "database", "shop", "username", "root@mysql_tenant", "mode", "mysql"),
            null, timeout);
        assertEquals("mysql", connector.requireMode(cfg));
        assertEquals("jdbc:mysql://localhost:2881/shop?allowLoadLocalInfile=false",
            connector.jdbcUrl(cfg));
        assertEquals("SELECT * FROM `shop`.`items` LIMIT 100 OFFSET 50",
            connector.pagedSelectSql("mysql", "shop", "items", 100, 50));
    }

    @Test
    void verifiesOracleModeIndependentlyAndChecksDriverPresence() {
        var cfg = new ConnectorConfig("oceanbase",
            Map.of("host", "localhost", "database", "hr", "username", "sys@oracle_tenant", "mode", "oracle"),
            null, timeout);
        assertEquals("oracle", connector.requireMode(cfg));
        assertEquals("jdbc:oceanbase://localhost:2881/hr", connector.jdbcUrl(cfg));
        assertEquals("SELECT * FROM \"HR\".\"EMP\" OFFSET 50 ROWS FETCH NEXT 100 ROWS ONLY",
            connector.pagedSelectSql("oracle", "HR", "EMP", 100, 50));

        ConnectorException err = assertThrows(ConnectorException.class, () -> connector.testConnection(cfg));
        assertEquals("OCEANBASE_DRIVER_MISSING", err.vendorCode());
    }

    @Test
    void rejectsMissingOrUnknownCompatibilityMode() {
        var missing = new ConnectorConfig("oceanbase",
            Map.of("host", "localhost", "database", "shop", "username", "root@sys"),
            null, timeout);
        assertThrows(ConnectorException.class, () -> connector.requireMode(missing));

        var invalid = new ConnectorConfig("oceanbase",
            Map.of("host", "localhost", "database", "shop", "username", "root@sys", "mode", "postgres"),
            null, timeout);
        assertThrows(ConnectorException.class, () -> connector.requireMode(invalid));
        assertThrows(ConnectorException.class, () -> connector.pagedSelectSql("postgres", "s", "t", 10, 0));
        assertFalse(connector.metadata().capabilities().schemaDdl());
        assertFalse(connector.metadata().capabilities().boundedRead());
    }
}
