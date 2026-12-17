package com.innodaredevil.dbbridge.engine.connector.postgresql;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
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
class PostgreSqlEdgeCaseTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>(PostgreSqlTestImage.configuredImage())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");

    private PostgreSqlConnector connector;

    @BeforeAll
    void setUp() throws SQLException {
        connector = new PostgreSqlConnector(
            secretId -> switch (secretId) {
                case "dbbridge" -> "dbbridge";
                case "restricted" -> "restricted";
                default -> null;
            });
        try (Connection connection = connection()) {
            connection.createStatement().execute("""
                CREATE TABLE "reserved.table" (
                  "part one" integer,
                  "part two" integer,
                  payload jsonb,
                  tags text[],
                  amount numeric(30,12),
                  payload_lob bytea,
                  created_at timestamp with time zone,
                  PRIMARY KEY ("part one", "part two")
                )
                """);
            connection.createStatement().execute(
                "CREATE ROLE dbbridge_readonly LOGIN PASSWORD 'restricted'");
            connection.createStatement().execute(
                "GRANT CONNECT ON DATABASE dbbridge TO dbbridge_readonly");
            connection.createStatement().execute(
                "REVOKE ALL ON TABLE \"reserved.table\" FROM dbbridge_readonly");
            connection.createStatement().execute("""
                CREATE TABLE "identity.table" (
                  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                  label text
                )
                """);
        }
    }

    @Test
    void discoversReservedCompositeIdentityAndNativeTypes() throws SQLException {
        PostgreSqlDiscovery discovery = connector.discover(validConfig());
        assertTrue(discovery.namespaces().contains("public"));
        PostgreSqlDiscovery.PostgreSqlTable reserved = discovery.tables().stream()
            .filter(table -> "reserved.table".equals(table.name()))
            .findFirst()
            .orElseThrow();
        assertEquals(2, reserved.primaryKeys().size());
        assertTrue(reserved.columns().stream()
            .anyMatch(column -> "jsonb".equals(column.nativeType())));
        assertTrue(reserved.columns().stream()
            .anyMatch(column -> "_text".equals(column.nativeType())));

        PostgreSqlDiscovery.PostgreSqlTable identity = discovery.tables().stream()
            .filter(table -> "identity.table".equals(table.name()))
            .findFirst()
            .orElseThrow();
        assertTrue(identity.columns().stream()
            .anyMatch(PostgreSqlDiscovery.PostgreSqlColumn::identity));
        assertEquals("VARCHAR", identity.columns().stream()
            .filter(column -> "label".equals(column.name()))
            .findFirst()
            .orElseThrow()
            .dataType());
    }

    @Test
    void arraySerializedSizeUsesUtf8Bytes() throws SQLException {
        try (Connection connection = connection()) {
            java.sql.Array array = connection.createArrayOf("text", new Object[]{"漢"});
            try {
                int expected = array.toString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                assertEquals(expected, PostgreSqlReader.serializedSize(array));
                assertTrue(expected > array.toString().length());
            } finally {
                array.free();
            }
        }
    }

    @Test
    void writesAndReadsCompositeNativeValues() throws Exception {
        try (Connection connection = connection()) {
            java.sql.Array tags = connection.createArrayOf("text",
                new Object[]{"alpha", "beta"});
            org.postgresql.util.PGobject json = new org.postgresql.util.PGobject();
            json.setType("jsonb");
            json.setValue("{\"nested\":{\"ok\":true}}");
            try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO "reserved.table"
                ("part one", "part two", payload, tags, amount, payload_lob, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
                statement.setInt(1, 7);
                statement.setInt(2, 11);
                statement.setObject(3, json);
                statement.setArray(4, tags);
                statement.setBigDecimal(5, new java.math.BigDecimal("123456789012.123456789"));
                statement.setBytes(6, new byte[]{0, 1, 2, 127});
                statement.setObject(7, java.time.OffsetDateTime.parse(
                    "2026-12-17T09:41:34+05:30"));
                statement.executeUpdate();
            }
        }

        try (PostgreSqlReader reader =
                 connector.openReader(validConfig(), "public", "reserved.table")) {
            Map<String, Object> row = reader.readBatch(
                new com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle
                    .BatchLimit(1, 4096)).getFirst();
            assertEquals(7, ((Number) row.get("part one")).intValue());
            assertEquals(
                new ObjectMapper().readTree("{\"nested\":{\"ok\":true}}"),
                new ObjectMapper().readTree(
                    ((org.postgresql.util.PGobject) row.get("payload")).getValue()));
            java.sql.Array tags = (java.sql.Array) row.get("tags");
            try {
                assertArrayEquals(new String[]{"alpha", "beta"}, (String[]) tags.getArray());
            } finally {
                tags.free();
            }
            assertEquals(0, ((java.math.BigDecimal) row.get("amount"))
                .compareTo(new java.math.BigDecimal("123456789012.123456789000")));
            try (PostgreSqlStreamingValue stream =
                     (PostgreSqlStreamingValue) row.get("payload_lob")) {
                assertArrayEquals(new byte[]{0, 1, 2, 127}, stream.readAllBytes());
            }
            assertEquals(java.time.OffsetDateTime.parse("2026-12-17T09:41:34+05:30").toInstant(),
                ((java.sql.Timestamp) row.get("created_at")).toInstant());
        }
    }

    @Test
    void duplicateCompositeKeyIsTypedAsDataAndRollbackIsClean() {
        Map<String, Object> duplicate = Map.of("part one", 21, "part two", 34);
        try (PostgreSqlWriter writer = connector.openWriter(
                validConfig(), "public", "reserved.table",
                List.of("part one", "part two"))) {
            writer.write(List.of(duplicate),
                new com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle
                    .BatchLimit(1, 1024));
            ConnectorException error = assertThrows(ConnectorException.class,
                () -> writer.write(List.of(duplicate),
                    new com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle
                        .BatchLimit(1, 1024)));
            assertEquals(ConnectorException.ErrorCategory.DATA, error.category());
        }
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT COUNT(*) FROM \"reserved.table\" WHERE \"part one\" = ? AND \"part two\" = ?")) {
            statement.setInt(1, 21);
            statement.setInt(2, 34);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                assertEquals(0, result.getInt(1));
            }
        } catch (SQLException error) {
            throw new AssertionError("Could not verify PostgreSQL rollback", error);
        }
    }

    @Test
    void restrictedUserCannotReadReservedTable() {
        PostgreSqlReader reader = connector.openReader(
            restrictedConfig(), "public", "reserved.table");
        ConnectorException error = assertThrows(ConnectorException.class,
            () -> reader.readBatch(
                new com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle
                    .BatchLimit(1, 1024)));
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION, error.category());
        reader.close();
    }

    @Test
    void cancellationReleasesReaderResources() {
        PostgreSqlReader reader = connector.openReader(
            validConfig(), "public", "identity.table");
        reader.cancel();
        assertTrue(reader.isClosed());
    }

    private com.innodaredevil.dbbridge.engine.connector.ConnectorConfig validConfig() {
        return new com.innodaredevil.dbbridge.engine.connector.ConnectorConfig(
            "postgresql",
            Map.of(
                "host", POSTGRES.getHost(),
                "port", Integer.toString(POSTGRES.getMappedPort(5432)),
                "database", "dbbridge",
                "username", "dbbridge"),
            new com.innodaredevil.dbbridge.engine.connector.ConnectorConfig
                .SecretReference("dbbridge"),
            Duration.ofSeconds(10));
    }

    private com.innodaredevil.dbbridge.engine.connector.ConnectorConfig restrictedConfig() {
        return new com.innodaredevil.dbbridge.engine.connector.ConnectorConfig(
            "postgresql",
            Map.of(
                "host", POSTGRES.getHost(),
                "port", Integer.toString(POSTGRES.getMappedPort(5432)),
                "database", "dbbridge",
                "username", "dbbridge_readonly"),
            new com.innodaredevil.dbbridge.engine.connector.ConnectorConfig
                .SecretReference("restricted"),
            Duration.ofSeconds(10));
    }

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
