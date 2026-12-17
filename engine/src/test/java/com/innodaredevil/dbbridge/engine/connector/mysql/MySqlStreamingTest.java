package com.innodaredevil.dbbridge.engine.connector.mysql;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.io.ByteArrayInputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MySqlStreamingTest {
    @Container
    private static final MySQLContainer<?> MYSQL =
        new MySQLContainer<>(MySqlTestContainerImage.configured())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");

    private MySqlConnector connector;

    @BeforeAll
    void createBlobTable() throws Exception {
        connector = new MySqlConnector(secret -> "blob-password".equals(secret)
            ? MYSQL.getPassword()
            : null);
        try (Connection connection = connection()) {
            connection.createStatement().execute(
                "CREATE TABLE blob_values (id INT PRIMARY KEY, payload LONGBLOB)");
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO blob_values VALUES (?, ?)")) {
                statement.setInt(1, 1);
                statement.setBytes(2, new byte[]{1, 2, 3, 4});
                statement.executeUpdate();
            }
        }
    }

    @Test
    void boundsBlobConsumptionAndReleasesCursorAfterConsumption() throws Exception {
        try (MySqlReader reader = connector.openReader(config(), "dbbridge", "blob_values")) {
            MySqlStreamingValue payload = stream(reader.readBatch(limit(3)).getFirst());
            assertThrows(java.io.IOException.class, () -> payload.readNBytes(4));
            assertThrows(ConnectorException.class, () -> reader.readBatch(limit(8)));
        }

        try (MySqlReader reader = connector.openReader(config(), "dbbridge", "blob_values")) {
            MySqlStreamingValue payload = stream(reader.readBatch(limit(5)).getFirst());
            assertArrayEquals(new byte[]{1, 2, 3, 4}, payload.readAllBytes());
            assertEquals(List.of(), reader.readBatch(limit(5)));
        }
    }

    @Test
    void writesBlobStreamWithinBatchByteLimit() throws Exception {
        byte[] expected = new byte[]{9, 8, 7};
        MySqlStreamingValue input = new MySqlStreamingValue(
            new ByteArrayInputStream(expected));
        try (MySqlWriter writer = connector.openWriter(
            config(), "dbbridge", "blob_values", List.of("id", "payload"))) {
            writer.write(List.of(Map.of("id", 2, "payload", input)), limit(4));
            writer.flush();
        }
        try (Connection connection = connection();
             ResultSet result = connection.createStatement().executeQuery(
                 "SELECT payload FROM blob_values WHERE id = 2")) {
            result.next();
            assertArrayEquals(expected, result.getBytes(1));
        }
    }

    @Test
    void rejectsOversizedBlobWriteAndRollsBackItsRow() throws Exception {
        MySqlStreamingValue input = new MySqlStreamingValue(
            new ByteArrayInputStream(new byte[]{5, 6, 7}));
        try (MySqlWriter writer = connector.openWriter(
            config(), "dbbridge", "blob_values", List.of("id", "payload"))) {
            ConnectorException error = assertThrows(
                ConnectorException.class,
                () -> writer.write(List.of(Map.of("id", 3, "payload", input)), limit(3)));
            assertEquals(
                com.innodaredevil.dbbridge.engine.connector.ConnectorException.ErrorCategory.DATA,
                error.category());
        }
        try (Connection connection = connection();
             ResultSet result = connection.createStatement().executeQuery(
                 "SELECT COUNT(*) FROM blob_values WHERE id = 3")) {
            result.next();
            assertEquals(0, result.getInt(1));
        }
    }

    @Test
    void rejectsUnboundedInputStreamBeforeWriting() throws Exception {
        try (MySqlWriter writer = connector.openWriter(
            config(), "dbbridge", "blob_values", List.of("id", "payload"))) {
            ConnectorException error = assertThrows(
                ConnectorException.class,
                () -> writer.write(List.of(Map.of(
                    "id", 4,
                    "payload", new ByteArrayInputStream(new byte[]{1, 2, 3}))),
                    limit(4)));
            assertEquals(
                com.innodaredevil.dbbridge.engine.connector.ConnectorException.ErrorCategory.DATA,
                error.category());
        }
        try (Connection connection = connection();
             ResultSet result = connection.createStatement().executeQuery(
                 "SELECT COUNT(*) FROM blob_values WHERE id = 4")) {
            result.next();
            assertEquals(0, result.getInt(1));
        }
    }

    private static MySqlStreamingValue stream(Map<String, Object> row) {
        return (MySqlStreamingValue) row.get("payload");
    }

    private static ConnectorLifecycle.BatchLimit limit(int maxBytes) {
        return new ConnectorLifecycle.BatchLimit(1, maxBytes);
    }

    private ConnectorConfig config() {
        return new ConnectorConfig(
            "mysql",
            Map.of("host", MYSQL.getHost(),
                "port", Integer.toString(MYSQL.getMappedPort(3306)),
                "database", "dbbridge",
                "username", MYSQL.getUsername(),
                "sslMode", "DISABLED"),
            new ConnectorConfig.SecretReference("blob-password"),
            Duration.ofSeconds(10));
    }

    private Connection connection() throws Exception {
        return DriverManager.getConnection(
            MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    }
}
