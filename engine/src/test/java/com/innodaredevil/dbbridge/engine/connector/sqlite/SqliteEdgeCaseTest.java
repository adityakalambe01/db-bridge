package com.innodaredevil.dbbridge.engine.connector.sqlite;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteEdgeCaseTest {
    private static final ConnectorLifecycle.BatchLimit LIMIT =
        new ConnectorLifecycle.BatchLimit(10, 1024);
    private final SqliteConnector connector = new SqliteConnector();

    @Test
    void embeddedEngineMatchesCompatibilityMatrixVersion() throws SQLException {
        String expectedVersion = System.getenv("DBBRIDGE_EXPECTED_SQLITE_VERSION");
        if (expectedVersion == null) return;

        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT sqlite_version()")) {
            assertTrue(result.next());
            assertEquals(expectedVersion, result.getString(1));
        }
    }

    @Test
    void boundedReaderPreservesDynamicallyTypedValues(@TempDir Path tempDir)
        throws SQLException {
        Path database = tempDir.resolve("dynamic.db");
        try (Connection connection = rawConnection(database)) {
            connection.createStatement().execute("CREATE TABLE dynamic_values (value)");
            connection.createStatement().execute("INSERT INTO dynamic_values VALUES (42)");
            connection.createStatement().execute("INSERT INTO dynamic_values VALUES ('text')");
            connection.createStatement().execute("INSERT INTO dynamic_values VALUES (NULL)");
            connection.createStatement().execute(
                "INSERT INTO dynamic_values VALUES (X'0102FF')");
        }

        try (SqliteReader reader = connector.openReader(config(database), "main",
            "dynamic_values")) {
            List<Map<String, Object>> rows = reader.readBatch(LIMIT);
            assertEquals(4, rows.size());
            assertInstanceOf(Number.class, rows.get(0).get("value"));
            assertEquals(42, ((Number) rows.get(0).get("value")).intValue());
            assertEquals("text", rows.get(1).get("value"));
            assertNull(rows.get(2).get("value"));
            assertArrayEquals(new byte[]{1, 2, (byte) 0xff},
                (byte[]) rows.get(3).get("value"));
        }
    }

    @Test
    void opensInMemoryDatabaseForConnectionTesting() {
        assertTrue(connector.metadata().capabilities().connectionTest());
        connector.testConnection(config(":memory:"));
    }

    @Test
    void discoveryMarksOnlyRowidAliasPrimaryKeysAsIdentity(@TempDir Path tempDir)
        throws SQLException {
        Path database = tempDir.resolve("identity.db");
        try (Connection connection = rawConnection(database)) {
            connection.createStatement().execute(
                "CREATE TABLE rowid_alias (id INTEGER PRIMARY KEY, value TEXT)");
            connection.createStatement().execute(
                "CREATE TABLE int_primary_key (id INT PRIMARY KEY, value TEXT)");
            connection.createStatement().execute(
                "CREATE TABLE no_rowid (id INTEGER PRIMARY KEY, value TEXT) WITHOUT ROWID");
            connection.createStatement().execute(
                "CREATE TABLE descending_pk (id INTEGER PRIMARY KEY DESC, value TEXT)");
        }

        SqliteDiscovery discovery = connector.discover(config(database));
        assertTrue(column(discovery, "rowid_alias").identity());
        assertFalse(column(discovery, "int_primary_key").identity());
        assertFalse(column(discovery, "no_rowid").identity());
        assertFalse(column(discovery, "descending_pk").identity());
    }

    @Test
    void oversizedRecordClosesReaderInsteadOfSkippingIt(@TempDir Path tempDir)
        throws SQLException {
        Path database = tempDir.resolve("oversized.db");
        try (Connection connection = rawConnection(database)) {
            connection.createStatement().execute("CREATE TABLE values_to_read (value TEXT)");
            connection.createStatement().execute(
                "INSERT INTO values_to_read VALUES ('this row is too large')");
            connection.createStatement().execute("INSERT INTO values_to_read VALUES ('next')");
        }

        SqliteReader reader = connector.openReader(config(database), "main", "values_to_read");
        ConnectorLifecycle.BatchLimit smallLimit = new ConnectorLifecycle.BatchLimit(1, 4);
        assertThrows(ConnectorException.class, () -> reader.readBatch(smallLimit));
        assertTrue(reader.isClosed());
        assertThrows(ConnectorException.class, () -> reader.readBatch(LIMIT));
    }

    @Test
    void rejectsUnknownConfigurationOptions(@TempDir Path tempDir) {
        ConnectorConfig invalid = new ConnectorConfig(
            "sqlite", Map.of("path", tempDir.resolve("typo.db").toString(),
                "readOnlyy", "true"), null, Duration.ofSeconds(2));
        ConnectorException error = assertThrows(
            ConnectorException.class, () -> connector.testConnection(invalid));
        assertEquals(ConnectorException.ErrorCategory.CONFIGURATION, error.category());
    }

    @Test
    void foreignKeyPragmaControlsConstraintEnforcement(@TempDir Path tempDir)
        throws SQLException {
        Path database = tempDir.resolve("foreign-keys.db");
        try (Connection connection = rawConnection(database)) {
            connection.createStatement().execute("CREATE TABLE parent (id INTEGER PRIMARY KEY)");
            connection.createStatement().execute(
                "CREATE TABLE child (parent_id INTEGER REFERENCES parent(id))");
        }
        try (SqliteWriter writer = connector.openWriter(
            config(database, true), "main", "child", List.of("parent_id"))) {
            ConnectorException violation = assertThrows(
                ConnectorException.class,
                () -> writer.write(List.of(Map.of("parent_id", 99)), LIMIT));
            assertTrue(violation.getMessage().contains("SQLite"));
        }
        try (SqliteWriter writer = connector.openWriter(
            config(database, false), "main", "child", List.of("parent_id"))) {
            writer.write(List.of(Map.of("parent_id", 99)), LIMIT);
            writer.flush();
        }
    }

    @Test
    void reportsLockedDatabaseAsRetryableBusyError(@TempDir Path tempDir)
        throws SQLException {
        Path database = tempDir.resolve("locked.db");
        try (Connection connection = rawConnection(database)) {
            connection.createStatement().execute("CREATE TABLE items (id INTEGER PRIMARY KEY)");
            connection.createStatement().execute("INSERT INTO items VALUES (1)");
        }

        try (Connection lock = rawConnection(database)) {
            lock.setAutoCommit(false);
            lock.createStatement().executeUpdate("UPDATE items SET id = 2 WHERE id = 1");
            try (SqliteWriter writer = connector.openWriter(
                config(database, 50), "main", "items", List.of("id"))) {
                ConnectorException error = assertThrows(
                    ConnectorException.class,
                    () -> writer.write(List.of(Map.of("id", 3)), LIMIT));
                assertEquals(ConnectorException.ErrorCategory.CONNECTION, error.category());
                assertEquals("SQLITE_BUSY", error.vendorCode());
                assertTrue(error.retryable());
            }
            lock.rollback();
        }
    }

    private static ConnectorConfig config(Path path) {
        return config(path, false);
    }

    private static ConnectorConfig config(Path path, boolean foreignKeys) {
        return new ConnectorConfig(
            "sqlite",
            Map.of("path", path.toString(), "foreignKeys", Boolean.toString(foreignKeys),
                "busyTimeoutMs", "100"),
            null,
            Duration.ofSeconds(2));
    }

    private static ConnectorConfig config(Path path, int busyTimeoutMs) {
        return new ConnectorConfig(
            "sqlite",
            Map.of("path", path.toString(), "busyTimeoutMs",
                Integer.toString(busyTimeoutMs)),
            null,
            Duration.ofSeconds(2));
    }

    private static ConnectorConfig config(String path) {
        return new ConnectorConfig(
            "sqlite", Map.of("path", path), null, Duration.ofSeconds(2));
    }

    private static Connection rawConnection(Path path) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + path);
    }

    private static SqliteDiscovery.SqliteColumn column(
        SqliteDiscovery discovery, String table
    ) {
        return discovery.tables().stream()
            .filter(found -> table.equals(found.name()))
            .flatMap(found -> found.columns().stream())
            .filter(found -> "id".equals(found.name()))
            .findFirst()
            .orElseThrow();
    }
}
