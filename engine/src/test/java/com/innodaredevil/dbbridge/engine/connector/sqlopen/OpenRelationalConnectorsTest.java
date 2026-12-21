package com.innodaredevil.dbbridge.engine.connector.sqlopen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry;
import com.innodaredevil.dbbridge.engine.connector.cockroachdb.CockroachDbConnector;
import com.innodaredevil.dbbridge.engine.connector.firebird.FirebirdConnector;
import com.innodaredevil.dbbridge.engine.connector.oceanbase.OceanBaseConnector;
import com.innodaredevil.dbbridge.engine.connector.tidb.TiDbConnector;
import com.innodaredevil.dbbridge.engine.connector.yugabytedb.YugabyteYsqlConnector;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OpenRelationalConnectorsTest {
    private final Duration timeout = Duration.ofSeconds(10);

    @Test
    void registersAllFiveProvidersIndependentlyViaSpi() {
        ConnectorRegistry registry = ConnectorRegistry.load();
        for (String id : new String[]{"cockroachdb", "tidb", "yugabytedb", "oceanbase", "firebird"}) {
            var reg = registry.all().stream()
                .filter(r -> id.equals(r.metadata().id()))
                .findFirst();
            assertTrue(reg.isPresent(), "Missing SPI connector: " + id);
            var caps = reg.orElseThrow().metadata().capabilities();
            assertFalse(caps.schemaDdl(), "Unverified provider must not claim DDL: " + id);
            assertFalse(caps.checkpointing(), "Unverified provider must not claim checkpointing: " + id);
        }
    }

    @Test
    void validatesCockroachAndTiDbUrlsAndRetryClassification() {
        var crdb = new CockroachDbConnector();
        var crdbCfg = new ConnectorConfig("cockroachdb",
            Map.of("host", "localhost", "database", "defaultdb", "username", "root"),
            null, timeout);
        assertTrue(crdb.jdbcUrl(crdbCfg).contains(":26257/defaultdb?sslmode=require"));
        assertEquals("SELECT * FROM \"public\".\"orders\" LIMIT 100 OFFSET 0",
            crdb.pagedSelectSql("public", "orders", 100, 0));

        var tidb = new TiDbConnector();
        var tidbCfg = new ConnectorConfig("tidb",
            Map.of("host", "localhost", "database", "app", "username", "root"),
            null, timeout);
        assertTrue(tidb.jdbcUrl(tidbCfg).contains(":4000/app?sslMode=REQUIRED&allowLoadLocalInfile=false"));
        assertEquals("SELECT * FROM `app`.`orders` LIMIT 50 OFFSET 10",
            tidb.pagedSelectSql("app", "orders", 50, 10));

        assertTrue(OpenSqlSupport.isSerializationRetry(new SQLException("retry", "40001")));
        assertTrue(OpenSqlSupport.isSerializationRetry(new SQLException("tidb conflict", "HY000", 9007)));
        var classified = OpenSqlSupport.classifySqlError(
            "cockroachdb", "CRDB", new SQLException("restart txn", "40001"));
        assertTrue(classified.retryable());
        assertEquals("CRDB_RETRY_SERIALIZATION", classified.vendorCode());
    }

    @Test
    void separatesYsqlFromYcqlAndRequiresExplicitOceanBaseMode() {
        var yb = new YugabyteYsqlConnector();
        var ysqlCfg = new ConnectorConfig("yugabytedb",
            Map.of("host", "localhost", "database", "yugabyte", "username", "yugabyte", "api", "ysql"),
            null, timeout);
        assertTrue(yb.jdbcUrl(ysqlCfg).contains(":5433/yugabyte"));

        var ycqlCfg = new ConnectorConfig("yugabytedb",
            Map.of("host", "localhost", "database", "ks", "username", "cassandra", "api", "ycql"),
            null, timeout);
        assertThrows(ConnectorException.class, () -> yb.jdbcUrl(ycqlCfg));

        var ob = new OceanBaseConnector();
        var missingMode = new ConnectorConfig("oceanbase",
            Map.of("host", "localhost", "database", "test", "username", "root@sys"),
            null, timeout);
        assertThrows(ConnectorException.class, () -> ob.jdbcUrl(missingMode));

        var mysqlMode = new ConnectorConfig("oceanbase",
            Map.of("host", "localhost", "database", "test", "username", "root@sys", "mode", "mysql"),
            null, timeout);
        assertTrue(ob.jdbcUrl(mysqlMode).startsWith("jdbc:mysql://localhost:2881/test"));
        assertEquals("SELECT * FROM \"HR\".\"EMP\" OFFSET 10 ROWS FETCH NEXT 25 ROWS ONLY",
            ob.pagedSelectSql("oracle", "HR", "EMP", 25, 10));
    }

    @Test
    void validatesFirebirdPagingAndReportsMissingJaybirdDriverExplicitly() {
        var fb = new FirebirdConnector();
        var cfg = new ConnectorConfig("firebird",
            Map.of("host", "localhost", "database", "/data/app.fdb", "username", "SYSDBA"),
            null, timeout);
        assertEquals("jdbc:firebirdsql://localhost:3050//data/app.fdb?encoding=UTF8", fb.jdbcUrl(cfg));
        assertEquals("SELECT * FROM \"ITEMS\" OFFSET 5 ROWS FETCH NEXT 20 ROWS ONLY",
            fb.pagedSelectSql("ITEMS", 20, 5));

        ConnectorException missing = assertThrows(ConnectorException.class, () -> fb.testConnection(cfg));
        assertEquals("FIREBIRD_DRIVER_MISSING", missing.vendorCode());
    }
}
