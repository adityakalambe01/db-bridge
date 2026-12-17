package com.innodaredevil.dbbridge.engine.connector.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SqliteProviderContractTest
    extends ConnectorProviderContractTest<SqliteDiscovery, Map<String, Object>> {
    private Path tempDir;
    private Path database;
    private SqliteConnector connector;
    private SqliteReader reader;
    private SqliteWriter writer;

    @BeforeAll
    void setUpDatabase(@TempDir Path tempDirectory) throws SQLException {
        tempDir = tempDirectory;
        connector = new SqliteConnector();
        database = tempDir.resolve("contract.db");
        try (Connection connection = connection()) {
            connection.createStatement().execute(
                "CREATE TABLE contract_read (id integer PRIMARY KEY, name text)");
            connection.createStatement().execute(
                "CREATE TABLE contract_write (id integer PRIMARY KEY, name text)");
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO contract_read (id, name) VALUES (?, ?)")) {
                for (int id = 1; id <= 3; id++) {
                    statement.setInt(1, id);
                    statement.setString(2, "name-" + id);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
        }
    }

    @Override
    protected Connector connector() {
        return connector;
    }

    @Override
    protected ConnectorConfig validConfig() {
        return config(database.toString(), false);
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return config(tempDir.resolve("missing-readonly.db").toString(), true);
    }

    private ConnectorConfig config(String path, boolean readOnly) {
        return new ConnectorConfig(
            "sqlite",
            Map.of("path", path, "readOnly", Boolean.toString(readOnly),
                "busyTimeoutMs", "100"),
            new ConnectorConfig.SecretReference("sqlite-no-secret"),
            Duration.ofSeconds(2));
    }

    @Override
    protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(2, 256);
    }

    @Override
    protected void testConnection(ConnectorConfig config) {
        connector.testConnection(config);
    }

    @Override
    protected SqliteDiscovery discover(ConnectorConfig config) {
        return connector.discover(config);
    }

    @Override
    protected SqliteReader openReader(ConnectorConfig config) {
        reader = connector.openReader(config, "main", "contract_read");
        return reader;
    }

    @Override
    protected SqliteReader openFailingReader(ConnectorConfig config) {
        reader = connector.openReader(config, "main", "missing_table");
        return reader;
    }

    @Override
    protected SqliteReader openOversizedRecordReader(ConnectorConfig config) {
        return openReader(config);
    }

    @Override
    protected SqliteWriter openWriter(ConnectorConfig config) {
        writer = connector.openWriter(
            config, "main", "contract_write", List.of("id", "name"));
        return writer;
    }

    @Override
    protected SqliteWriter openFailingWriter(ConnectorConfig config) {
        writer = connector.openWriter(
            config, "main", "missing_table", List.of("id", "name"));
        return writer;
    }

    @Override
    protected List<Map<String, Object>> sampleWriteBatch() {
        return List.of(row(100, "written"));
    }

    @Override
    protected List<Map<String, Object>> expectedReadRecords() {
        return List.of(row(1, "name-1"), row(2, "name-2"), row(3, "name-3"));
    }

    @Override
    protected List<Map<String, Object>> oversizedWriteBatch(
        ConnectorLifecycle.BatchLimit limit
    ) {
        return List.of(row(200, "x".repeat(limit.maxBytes() + 1)));
    }

    @Override
    protected ToIntFunction<Map<String, Object>> serializedSize() {
        return row -> row.values().stream()
            .mapToInt(SqliteReader::serializedSize).sum();
    }

    @Override
    protected void assertWrittenBatch(List<Map<String, Object>> expected) {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT id, name FROM contract_write WHERE id = ?")) {
            Map<String, Object> row = expected.get(0);
            statement.setInt(1, ((Number) row.get("id")).intValue());
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                if (!row.get("name").equals(result.getString("name"))) {
                    throw new AssertionError("SQLite write did not persist the batch");
                }
            }
        } catch (SQLException error) {
            throw new AssertionError("Could not verify SQLite write", error);
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        try (Connection connection = connection();
             ResultSet result = connection.createStatement().executeQuery(
                 "SELECT COUNT(*) FROM contract_write WHERE id = 200")) {
            result.next();
            if (result.getInt(1) != 0) {
                throw new AssertionError("Oversized write partially persisted");
            }
        } catch (SQLException error) {
            throw new AssertionError("Could not verify rollback", error);
        }
    }

    @Override
    protected void assertReaderReleased() {
        if (reader != null && !reader.isClosed()) {
            throw new AssertionError("SQLite reader resources remain open");
        }
    }

    @Override
    protected void assertWriterReleased() {
        if (writer != null && !writer.isClosed()) {
            throw new AssertionError("SQLite writer resources remain open");
        }
    }

    @Override
    protected void invokeFailureScenario() {
        connector.testConnection(invalidConfig());
    }

    @Test
    void rejectsUnsafeConfigAndRecordColumns() {
        ConnectorException uri = assertThrows(
            ConnectorException.class,
            () -> connector.testConnection(config("file:/tmp/db.sqlite", false)));
        assertEquals(ConnectorException.ErrorCategory.CONFIGURATION, uri.category());
        try (SqliteWriter writer = openWriter(validConfig())) {
            assertThrows(ConnectorException.class,
                () -> writer.write(List.of(Map.of("id", 1)),
                    batchLimit()));
        }
    }

    private Connection connection() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database);
    }

    private Map<String, Object> row(int id, String name) {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name);
        return row;
    }
}
