package com.innodaredevil.dbbridge.engine.connector.analytical;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry;
import com.innodaredevil.dbbridge.engine.connector.derby.DerbyConnector;
import com.innodaredevil.dbbridge.engine.connector.duckdb.DuckDbConnector;
import com.innodaredevil.dbbridge.engine.connector.hsqldb.HsqldbConnector;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Phase3SqlConnectorsTest {
    private final Duration timeout = Duration.ofSeconds(10);

    @Test
    void registersEmbeddedProvidersAndEnforcesPathPolicy(@TempDir Path tempDir) {
        ConnectorRegistry registry = ConnectorRegistry.load();
        for (String id : List.of("h2", "hsqldb", "derby", "duckdb")) {
            assertTrue(registry.all().stream().anyMatch(r -> id.equals(r.metadata().id())),
                "Missing embedded SPI connector: " + id);
        }

        Path allowed = tempDir.resolve("allowed");
        Path outside = tempDir.resolve("outside").resolve("db");

        var hsqldb = new HsqldbConnector();
        assertEquals("jdbc:hsqldb:mem:dev", hsqldb.jdbcUrl(new ConnectorConfig(
            "hsqldb", Map.of("mode", "mem", "path", "dev"), null, timeout)));
        assertThrows(ConnectorException.class, () -> hsqldb.jdbcUrl(new ConnectorConfig(
            "hsqldb", Map.of("mode", "file", "path", outside.toString(),
                "allowedRoot", allowed.toString()), null, timeout)));
        assertEquals("HSQLDB_DRIVER_MISSING", assertThrows(ConnectorException.class,
            () -> hsqldb.testConnection(new ConnectorConfig(
                "hsqldb", Map.of("mode", "mem", "path", "dev"), null, timeout))).vendorCode());

        var derby = new DerbyConnector();
        assertEquals("jdbc:derby://localhost:1527/app", derby.jdbcUrl(new ConnectorConfig(
            "derby", Map.of("mode", "network", "path", "localhost:1527/app"), null, timeout)));
        assertThrows(ConnectorException.class, () -> derby.jdbcUrl(new ConnectorConfig(
            "derby", Map.of("mode", "embedded", "path", outside.toString(),
                "allowedRoot", allowed.toString()), null, timeout)));
        assertEquals("DERBY_DRIVER_MISSING", assertThrows(ConnectorException.class,
            () -> derby.testConnection(new ConnectorConfig(
                "derby", Map.of("mode", "network", "path", "localhost:1527/app"), null, timeout))).vendorCode());

        var duckdb = new DuckDbConnector();
        assertEquals("jdbc:duckdb:", duckdb.jdbcUrl(new ConnectorConfig(
            "duckdb", Map.of("mode", "mem", "path", ":memory:"), null, timeout)));
        assertThrows(ConnectorException.class, () -> duckdb.jdbcUrl(new ConnectorConfig(
            "duckdb", Map.of("mode", "file", "path", outside.toString(),
                "allowedRoot", allowed.toString()), null, timeout)));
        assertEquals("DUCKDB_DRIVER_MISSING", assertThrows(ConnectorException.class,
            () -> duckdb.testConnection(new ConnectorConfig(
                "duckdb", Map.of("mode", "mem", "path", ":memory:"), null, timeout))).vendorCode());
    }

    @Test
    void enforcesWarehouseStagingScanLimitsAndNoDdlClaims() {
        assertEquals(10, AnalyticalWarehouseProfiles.all().size());
        for (var profile : AnalyticalWarehouseProfiles.all()) {
            assertTrue(profile.requiresScanCostLimit(), "Scan limit required for " + profile.id());
            assertTrue(profile.defaultMaxScanMb() > 0);
            assertFalse(profile.capabilities().schemaDdl(), "No DDL claim for " + profile.id());
            assertFalse(profile.capabilities().checkpointing(), "No checkpoint claim for " + profile.id());
        }

        for (String staged : List.of("snowflake", "bigquery", "redshift", "synapse")) {
            var p = AnalyticalWarehouseProfiles.findById(staged).orElseThrow();
            assertTrue(p.requiresOperatorStaging());
            var blocked = SqlPairCompatibilityPlanner.evaluate(
                "postgresql", p.capabilities(), staged, p.capabilities(), Set.of());
            assertEquals(PairStatus.REQUIRES_USER_DECISION, blocked.status());
            assertTrue(blocked.requiredPolicies().contains("staging_config"));
        }
    }
}
