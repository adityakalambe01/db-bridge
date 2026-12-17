package com.innodaredevil.dbbridge.engine.connector.postgresql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgreSqlStreamingTest {
    private static final int PAYLOAD_SIZE = 1024 * 1024;
    private static final ConnectorLifecycle.BatchLimit LIMIT =
        new ConnectorLifecycle.BatchLimit(1, PAYLOAD_SIZE + 1024);
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>(PostgreSqlTestImage.configuredImage())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");
    private PostgreSqlConnector connector;
    private byte[] payload;

    @BeforeAll
    void setUp() throws SQLException {
        connector = new PostgreSqlConnector(
            id -> "dbbridge".equals(id) ? "dbbridge" : null);
        payload = new byte[PAYLOAD_SIZE];
        Arrays.fill(payload, (byte) 0x5a);
        try (Connection connection = connection()) {
            connection.createStatement().execute(
                "CREATE TABLE stream_source (id integer PRIMARY KEY, payload bytea)");
            connection.createStatement().execute(
                "CREATE TABLE stream_target (id integer PRIMARY KEY, payload bytea)");
            connection.createStatement().execute(
                "CREATE TABLE stream_multi (id integer, first_value bytea, second_value bytea)");
            try (var insert = connection.prepareStatement(
                "INSERT INTO stream_source VALUES (1, ?)")) {
                insert.setBytes(1, payload);
                insert.executeUpdate();
            }
            try (var insert = connection.prepareStatement(
                "INSERT INTO stream_multi VALUES (1, ?, ?)")) {
                insert.setBytes(1, new byte[20]);
                insert.setBytes(2, new byte[20]);
                insert.executeUpdate();
            }
        }
    }

    @Test
    void streamsLargeByteaAndRequiresConsumptionBeforeAdvancing() throws Exception {
        try (PostgreSqlReader reader =
                 connector.openReader(config(), "public", "stream_source")) {
            Map<String, Object> row = reader.readBatch(LIMIT).getFirst();
            PostgreSqlStreamingValue stream =
                assertInstanceOf(PostgreSqlStreamingValue.class, row.get("payload"));
            assertThrows(ConnectorException.class, () -> reader.readBatch(LIMIT));

            try (PostgreSqlWriter writer = connector.openWriter(
                    config(), "public", "stream_target", List.of("id", "payload"))) {
                writer.write(List.of(Map.of("id", row.get("id"), "payload", stream)), LIMIT);
                writer.flush();
            }
            assertTrue(stream.isFullyConsumed());
            assertTrue(reader.readBatch(LIMIT).isEmpty());
        }
        try (Connection connection = connection();
             ResultSet result = connection.createStatement().executeQuery("""
                 SELECT octet_length(payload),
                        payload = (SELECT payload FROM stream_source WHERE id = 1)
                 FROM stream_target WHERE id = 1
                 """)) {
            result.next();
            assertEquals(PAYLOAD_SIZE, result.getInt(1));
            assertTrue(result.getBoolean(2));
        }
    }

    @Test
    void streamEnforcesTheAssignedByteCap() throws Exception {
        PostgreSqlStreamingValue stream =
            new PostgreSqlStreamingValue(new java.io.ByteArrayInputStream(payload));
        stream.addBudget(new PostgreSqlStreamingValue.ByteBudget(32));
        assertThrows(java.io.IOException.class, stream::readAllBytes);
        stream.close();
    }

    @Test
    void multipleStreamsShareTheirRowByteBudget() throws Exception {
        var limit = new ConnectorLifecycle.BatchLimit(1, 30);
        try (PostgreSqlReader reader =
                 connector.openReader(config(), "public", "stream_multi")) {
            Map<String, Object> row = reader.readBatch(limit).getFirst();
            PostgreSqlStreamingValue first =
                (PostgreSqlStreamingValue) row.get("first_value");
            PostgreSqlStreamingValue second =
                (PostgreSqlStreamingValue) row.get("second_value");
            assertEquals(20, first.readAllBytes().length);
            assertThrows(java.io.IOException.class, second::readAllBytes);
        }
    }

    private ConnectorConfig config() {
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

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
