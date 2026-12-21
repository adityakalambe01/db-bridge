package com.innodaredevil.dbbridge.engine.connector.mariadb;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MariaDbProviderContractTest
    extends ConnectorProviderContractTest<MariaDbDiscovery, Map<String, Object>> {
    @Container
    private static final MariaDBContainer<?> MARIADB =
        new MariaDBContainer<>(MariaDbTestContainerImage.configured())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");

    private MariaDbConnector connector;
    private MariaDbReader reader;
    private MariaDbWriter writer;

    @BeforeAll
    void setUpDatabase() throws SQLException {
        connector = new MariaDbConnector(
            secretId -> "mariadb-password".equals(secretId) ? "dbbridge" : null);
        try (Connection connection = connection()) {
            connection.createStatement().execute(
                "CREATE TABLE contract_read (id INT PRIMARY KEY, name VARCHAR(100))"
                    + " CHARACTER SET utf8mb4 COLLATE utf8mb4_bin");
            connection.createStatement().execute(
                "CREATE TABLE contract_write (id INT PRIMARY KEY, `value` VARCHAR(100))"
                    + " CHARACTER SET utf8mb4 COLLATE utf8mb4_bin");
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
        return config(MARIADB.getHost(), MARIADB.getMappedPort(3306),
            "dbbridge", "dbbridge", "mariadb-password");
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return config("127.0.0.1", 1, "dbbridge", "dbbridge", "mariadb-password");
    }

    private ConnectorConfig config(
        String host, int port, String database, String username, String secret
    ) {
        return new ConnectorConfig(
            "mariadb",
            Map.of("host", host, "port", Integer.toString(port),
                "database", database, "username", username, "sslMode", "disable"),
            new ConnectorConfig.SecretReference(secret),
            Duration.ofSeconds(5));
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
    protected MariaDbDiscovery discover(ConnectorConfig config) {
        return connector.discover(config);
    }

    @Override
    protected MariaDbReader openReader(ConnectorConfig config) {
        reader = connector.openReader(config, "dbbridge", "contract_read");
        return reader;
    }

    @Override
    protected MariaDbReader openFailingReader(ConnectorConfig config) {
        reader = connector.openReader(config, "dbbridge", "missing_table");
        return reader;
    }

    @Override
    protected MariaDbReader openOversizedRecordReader(ConnectorConfig config) {
        return openReader(config);
    }

    @Override
    protected MariaDbWriter openWriter(ConnectorConfig config) {
        writer = connector.openWriter(
            config, "dbbridge", "contract_write", List.of("id", "value"));
        return writer;
    }

    @Override
    protected MariaDbWriter openFailingWriter(ConnectorConfig config) {
        writer = connector.openWriter(
            config, "dbbridge", "missing_table", List.of("id", "value"));
        return writer;
    }

    @Override
    protected List<Map<String, Object>> sampleWriteBatch() {
        return List.of(row(100, "München 😀"));
    }

    @Override
    protected List<Map<String, Object>> expectedReadRecords() {
        return List.of(readRow(1, "name-1"), readRow(2, "name-2"), readRow(3, "name-3"));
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
            .mapToInt(MariaDbReader::serializedSize).sum();
    }

    @Override
    protected void assertWrittenBatch(List<Map<String, Object>> expected) {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT id, `value` FROM contract_write WHERE id = ?")) {
            Map<String, Object> row = expected.get(0);
            statement.setInt(1, ((Number) row.get("id")).intValue());
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                assertEquals(row.get("value"), result.getString("value"));
            }
        } catch (SQLException error) {
            throw new AssertionError("Could not verify MariaDB write", error);
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        try (Connection connection = connection();
             ResultSet result = connection.createStatement().executeQuery(
                 "SELECT COUNT(*) FROM contract_write WHERE id = 200")) {
            result.next();
            assertEquals(0, result.getInt(1));
        } catch (SQLException error) {
            throw new AssertionError("Could not verify MariaDB rollback", error);
        }
    }

    @Override
    protected void assertReaderReleased() {
        if (reader != null && !reader.isClosed()) {
            throw new AssertionError("MariaDB reader resources remain open");
        }
    }

    @Override
    protected void assertWriterReleased() {
        if (writer != null && !writer.isClosed()) {
            throw new AssertionError("MariaDB writer resources remain open");
        }
    }

    @Override
    protected void invokeFailureScenario() {
        connector.testConnection(invalidConfig());
    }

    @Test
    void rejectsDuplicateKeysOnInsert() {
        try (MariaDbWriter writer = openWriter(validConfig())) {
            ConnectorException duplicate = assertThrows(
                ConnectorException.class,
                () -> writer.write(List.of(row(101, "first"), row(101, "second")),
                    batchLimit()));
            assertEquals(ConnectorException.ErrorCategory.DATA, duplicate.category());
        }
    }

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(
            MARIADB.getJdbcUrl(), MARIADB.getUsername(), MARIADB.getPassword());
    }

    private Map<String, Object> row(int id, String value) {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("value", value);
        return row;
    }

    private Map<String, Object> readRow(int id, String name) {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name);
        return row;
    }
}
