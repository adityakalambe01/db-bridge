package com.innodaredevil.dbbridge.engine.connector.postgresql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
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
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgreSqlProviderContractTest
    extends ConnectorProviderContractTest<PostgreSqlDiscovery, Map<String, Object>> {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>(PostgreSqlTestImage.configuredImage())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");

    private PostgreSqlConnector connector;
    private PostgreSqlReader reader;
    private PostgreSqlWriter writer;

    @BeforeAll
    void setUpDatabase() throws SQLException {
        connector = new PostgreSqlConnector(
            secretId -> "dbbridge".equals(secretId) ? "dbbridge" : null);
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
        return new ConnectorConfig(
            "postgresql",
            Map.of(
                "host", POSTGRES.getHost(),
                "port", Integer.toString(POSTGRES.getMappedPort(5432)),
                "database", "dbbridge",
                "username", "dbbridge"),
            new ConnectorConfig.SecretReference("dbbridge"),
            Duration.ofSeconds(10));
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return new ConnectorConfig(
            "postgresql",
            Map.of("host", "127.0.0.1", "port", "1",
                "database", "missing", "username", "missing"),
            new ConnectorConfig.SecretReference("missing"),
            Duration.ofMillis(500));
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
    protected PostgreSqlDiscovery discover(ConnectorConfig config) {
        return connector.discover(config);
    }

    @Override
    protected PostgreSqlReader openReader(ConnectorConfig config) {
        reader = connector.openReader(config, "public", "contract_read");
        return reader;
    }

    @Override
    protected PostgreSqlReader openFailingReader(ConnectorConfig config) {
        reader = connector.openReader(config, "public", "missing_table");
        return reader;
    }

    @Override
    protected PostgreSqlReader openOversizedRecordReader(ConnectorConfig config) {
        return openReader(config);
    }

    @Override
    protected PostgreSqlWriter openWriter(ConnectorConfig config) {
        writer = connector.openWriter(
            config, "public", "contract_write", List.of("id", "name"));
        return writer;
    }

    @Override
    protected PostgreSqlWriter openFailingWriter(ConnectorConfig config) {
        writer = connector.openWriter(
            config, "public", "missing_table", List.of("id", "name"));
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
            .mapToInt(PostgreSqlReader::serializedSize).sum();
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
                    throw new AssertionError("PostgreSQL write did not persist the batch");
                }
            }
        } catch (SQLException error) {
            throw new AssertionError("Could not verify PostgreSQL write", error);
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
            throw new AssertionError("PostgreSQL reader resources remain open");
        }
    }

    @Override
    protected void assertWriterReleased() {
        if (writer != null && !writer.isClosed()) {
            throw new AssertionError("PostgreSQL writer resources remain open");
        }
    }

    @Override
    protected void invokeFailureScenario() {
        connector.testConnection(invalidConfig());
    }

    @org.junit.jupiter.api.Test
    void writerRejectsMissingAndUnmappedRecordFields() {
        try (PostgreSqlWriter writer = openWriter(validConfig())) {
            ConnectorException missing = assertThrows(ConnectorException.class,
                () -> writer.write(List.of(Map.of("id", 1)), batchLimit()));
            assertEquals(ConnectorException.ErrorCategory.DATA, missing.category());
            ConnectorException extra = assertThrows(ConnectorException.class,
                () -> writer.write(
                    List.of(Map.of("id", 1, "name", "name", "ignored", true)),
                    batchLimit()));
            assertEquals(ConnectorException.ErrorCategory.DATA, extra.category());
        }
    }

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private Map<String, Object> row(int id, String name) {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name);
        return row;
    }
}
