package com.innodaredevil.dbbridge.engine.connector.sqlopen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry;
import com.innodaredevil.dbbridge.engine.connector.db2.Db2Connector;
import com.innodaredevil.dbbridge.engine.connector.oracle.OracleConnector;
import com.innodaredevil.dbbridge.engine.connector.sapase.SapAseConnector;
import com.innodaredevil.dbbridge.engine.connector.saphana.SapHanaConnector;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EnterpriseSqlConnectorsTest {
    private final Duration timeout = Duration.ofSeconds(10);

    @Test
    void registersAllFourEnterpriseProvidersWithNoFalseDdlClaims() {
        ConnectorRegistry registry = ConnectorRegistry.load();
        for (String id : List.of("oracle", "db2", "sap-hana", "sap-ase")) {
            var reg = registry.all().stream()
                .filter(r -> id.equals(r.metadata().id()))
                .findFirst();
            assertTrue(reg.isPresent(), "Missing SPI connector: " + id);
            var caps = reg.orElseThrow().metadata().capabilities();
            assertFalse(caps.schemaDdl(), "Enterprise provider must not claim DDL: " + id);
            assertFalse(caps.checkpointing(), "Enterprise provider must not claim checkpointing: " + id);
        }
    }

    @Test
    void validatesOracleTlsNumberPolicyAndMissingDriver() {
        var oracle = new OracleConnector();
        var cfg = new ConnectorConfig("oracle",
            Map.of("host", "ora.local", "serviceName", "FREEPDB1", "username", "app",
                "numberPrecisionPolicy", "decimal"),
            null, timeout);
        assertTrue(oracle.jdbcUrl(cfg).contains("PROTOCOL=tcps"));
        assertTrue(oracle.jdbcUrl(cfg).contains("SERVICE_NAME=FREEPDB1"));
        assertEquals("SELECT * FROM \"APP\".\"ORDERS\" OFFSET 10 ROWS FETCH NEXT 50 ROWS ONLY",
            oracle.pagedSelectSql("APP", "ORDERS", 50, 10));

        var badPolicy = new ConnectorConfig("oracle",
            Map.of("host", "ora.local", "serviceName", "FREEPDB1", "username", "app",
                "numberPrecisionPolicy", "float"),
            null, timeout);
        assertThrows(ConnectorException.class, () -> oracle.jdbcUrl(badPolicy));

        var missing = assertThrows(ConnectorException.class, () -> oracle.testConnection(cfg));
        assertEquals("ORACLE_DRIVER_MISSING", missing.vendorCode());
    }

    @Test
    void validatesDb2HanaAseUrlsAndExplicitMissingDrivers() {
        var db2 = new Db2Connector();
        var db2Cfg = new ConnectorConfig("db2",
            Map.of("host", "db2.local", "database", "SAMPLE", "username", "db2inst1"),
            null, timeout);
        assertEquals("jdbc:db2://db2.local:50000/SAMPLE:sslConnection=true;", db2.jdbcUrl(db2Cfg));
        assertEquals("DB2_DRIVER_MISSING",
            assertThrows(ConnectorException.class, () -> db2.testConnection(db2Cfg)).vendorCode());

        var hana = new SapHanaConnector();
        var hanaCfg = new ConnectorConfig("sap-hana",
            Map.of("host", "hana.local", "database", "HXE", "username", "SYSTEM"),
            null, timeout);
        assertEquals("jdbc:sap://hana.local:30015?encrypt=true&databaseName=HXE", hana.jdbcUrl(hanaCfg));
        assertTrue(hana.metadata().driverName().contains("redistribution restricted"));
        assertEquals("SAP-HANA_DRIVER_MISSING",
            assertThrows(ConnectorException.class, () -> hana.testConnection(hanaCfg)).vendorCode());

        var ase = new SapAseConnector();
        var aseCfg = new ConnectorConfig("sap-ase",
            Map.of("host", "ase.local", "database", "pubs2", "username", "sa"),
            null, timeout);
        assertEquals("jdbc:sybase:Tds:ase.local:5000/pubs2?ENABLE_SSL=true", ase.jdbcUrl(aseCfg));
        assertEquals("SELECT TOP 25 * FROM \"dbo\".\"titles\"",
            ase.boundedTopSelectSql("dbo", "titles", 25));
        assertEquals("SAP-ASE_DRIVER_MISSING",
            assertThrows(ConnectorException.class, () -> ase.testConnection(aseCfg)).vendorCode());
    }

    @Test
    void gatesEnterpriseDirectedPairsAsUnsupportedUntilReadWriteExist() {
        ConnectorRegistry registry = ConnectorRegistry.load();
        for (String id : List.of("oracle", "db2", "sap-hana", "sap-ase")) {
            var caps = registry.all().stream()
                .filter(r -> id.equals(r.metadata().id())).findFirst().orElseThrow()
                .metadata().capabilities();
            var blocked = SqlPairCompatibilityPlanner.evaluate("postgresql", caps, id, caps, Set.of());
            assertEquals(PairStatus.UNSUPPORTED, blocked.status());
        }
    }
}
