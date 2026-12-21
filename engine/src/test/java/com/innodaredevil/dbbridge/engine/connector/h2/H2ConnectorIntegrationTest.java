package com.innodaredevil.dbbridge.engine.connector.h2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class H2ConnectorIntegrationTest {
    private final H2Connector connector = new H2Connector();

    @Test
    void discoversReadsAndWritesInMemoryDatabase() throws Exception {
        String dbName = "dbbridge_" + UUID.randomUUID().toString().replace("-", "");
        ConnectorConfig config = new ConnectorConfig(
            "h2",
            Map.of("mode", "mem", "path", dbName, "dbCloseDelaySeconds", "60"),
            null,
            Duration.ofSeconds(10));

        try (Connection conn = DriverManager.getConnection(
            "jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=60", "sa", "");
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE \"items\" (\"id\" INT PRIMARY KEY, \"name\" VARCHAR(100) NOT NULL)");
            stmt.execute("INSERT INTO \"items\" VALUES (1, 'alpha'), (2, 'beta'), (3, 'gamma')");
        }

        connector.testConnection(config);
        H2Discovery discovery = connector.discover(config);
        assertTrue(discovery.schemas().contains("PUBLIC"));
        H2Discovery.H2Table table = discovery.tables().stream()
            .filter(t -> "items".equals(t.name()))
            .findFirst().orElseThrow();
        assertEquals(List.of("id"), table.primaryKeys());
        assertEquals(2, table.columns().size());

        try (H2Writer writer = connector.openWriter(config, "PUBLIC", "items", List.of("id", "name"))) {
            writer.write(List.of(
                Map.of("id", 4, "name", "delta"),
                Map.of("id", 5, "name", "epsilon")),
                new ConnectorLifecycle.BatchLimit(10, 4096));
            writer.flush();
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        try (H2Reader reader = connector.openReader(config, "PUBLIC", "items")) {
            ConnectorLifecycle.BatchLimit limit = new ConnectorLifecycle.BatchLimit(2, 4096);
            while (true) {
                List<Map<String, Object>> batch = reader.readBatch(limit);
                if (batch.isEmpty()) break;
                assertTrue(batch.size() <= 2);
                rows.addAll(batch);
            }
        }
        assertEquals(5, rows.size());
    }

    @Test
    void enforcesOversizedBatchAndConstraintRollback() throws Exception {
        String dbName = "dbbridge_" + UUID.randomUUID().toString().replace("-", "");
        ConnectorConfig config = new ConnectorConfig(
            "h2",
            Map.of("mode", "mem", "path", dbName, "dbCloseDelaySeconds", "60"),
            null,
            Duration.ofSeconds(10));
        try (Connection conn = DriverManager.getConnection(
            "jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=60", "sa", "");
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE \"users\" (\"id\" INT PRIMARY KEY, \"email\" VARCHAR(80))");
        }

        try (H2Writer writer = connector.openWriter(config, "PUBLIC", "users", List.of("id", "email"))) {
            assertThrows(ConnectorException.class, () -> writer.write(
                List.of(Map.of("id", 1, "email", "very-long-email@example.com")),
                new ConnectorLifecycle.BatchLimit(10, 4)));

            writer.write(List.of(Map.of("id", 1, "email", "a@b.test")),
                new ConnectorLifecycle.BatchLimit(10, 1024));
            writer.flush();

            ConnectorException dup = assertThrows(ConnectorException.class, () -> writer.write(
                List.of(Map.of("id", 1, "email", "dup@b.test")),
                new ConnectorLifecycle.BatchLimit(10, 1024)));
            assertEquals("H2_CONSTRAINT", dup.vendorCode());
        }
    }

    @Test
    void enforcesFilePathPolicyAndRejectsUnsafeUrls(@TempDir Path tempDir) {
        Path allowed = tempDir.resolve("allowed");
        Path outside = tempDir.resolve("outside").resolve("db");
        ConnectorConfig outsideCfg = new ConnectorConfig(
            "h2",
            Map.of("mode", "file", "path", outside.toString(), "allowedRoot", allowed.toString()),
            null,
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class, () -> connector.testConnection(outsideCfg));

        ConnectorConfig injectionCfg = new ConnectorConfig(
            "h2",
            Map.of("mode", "mem", "path", "test;INIT=RUNSCRIPT FROM 'evil.sql'"),
            null,
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class, () -> connector.testConnection(injectionCfg));

        Path insideDb = allowed.resolve("sample");
        ConnectorConfig readOnlyCfg = new ConnectorConfig(
            "h2",
            Map.of("mode", "file", "path", insideDb.toString(),
                "allowedRoot", allowed.toString(), "readOnly", "true"),
            null,
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> connector.openWriter(readOnlyCfg, "PUBLIC", "t", List.of("id")));
        assertFalse(connector.metadata().capabilities().schemaDdl());
    }
}
