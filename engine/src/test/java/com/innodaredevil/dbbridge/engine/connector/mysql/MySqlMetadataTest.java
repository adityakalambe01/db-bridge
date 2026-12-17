package com.innodaredevil.dbbridge.engine.connector.mysql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.SQLException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MySqlMetadataTest {
    @Container
    private static final MySQLContainer<?> MYSQL =
        new MySQLContainer<>(MySqlTestContainerImage.configured())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");

    private MySqlConnector connector;

    @BeforeAll
    void createFeatureTable() throws Exception {
        connector = new MySqlConnector(secretId ->
            "mysql-password".equals(secretId) ? "dbbridge" : null);
        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())) {
            connection.createStatement().execute("""
                CREATE TABLE mysql_features (
                  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
                  amount INT UNSIGNED NOT NULL,
                  event_date DATE,
                  base_value INT,
                  generated_value INT GENERATED ALWAYS AS (base_value * 2) STORED,
                  label VARCHAR(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
                )
                """);
        }
    }

    @Test
    void discoversUnsignedGeneratedDateAndCharsetMetadata() {
        MySqlDiscovery discovery = connector.discover(config());
        MySqlDiscovery.MySqlTable table = discovery.tables().stream()
            .filter(candidate -> "mysql_features".equals(candidate.name()))
            .findFirst()
            .orElseThrow();

        assertTrue(Boolean.TRUE.equals(column(table, "amount").vendorMetadata().get("unsigned")));
        assertTrue(column(table, "id").identity());
        assertEquals("DATE", column(table, "event_date").nativeType().toUpperCase());
        assertTrue(column(table, "generated_value").vendorMetadata()
            .get("extra").toString().contains("STORED GENERATED"));
        assertTrue(column(table, "generated_value").vendorMetadata()
            .get("generationExpression").toString().contains("base_value"));
        assertEquals("utf8mb4_bin",
            column(table, "label").vendorMetadata().get("collation"));
    }

    @Test
    void mapsPermissionFailuresWithoutExposingDatabaseDetails() {
        ConnectorException error = MySqlCatalog.sqlError(
            new SQLException("access denied for secret-user", "42000", 1142));
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION, error.category());
        assertEquals("1142", error.vendorCode());
        assertEquals("MySQL operation failed", error.getMessage());
    }

    @Test
    void preservesMaximumUnsignedIntegersWhenReading() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())) {
            connection.createStatement().execute("""
                INSERT INTO mysql_features
                  (id, amount, base_value, label)
                VALUES
                  (18446744073709551615, 4294967295, 1, 'München 😀')
                """);
        }

        try (MySqlReader reader = connector.openReader(config(), "dbbridge", "mysql_features")) {
            Map<String, Object> row = reader.readBatch(
                new com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BatchLimit(
                    1, 256)).getFirst();
            assertEquals("18446744073709551615", row.get("id").toString());
            assertEquals("4294967295", row.get("amount").toString());
            assertEquals("München 😀", row.get("label"));
        }
    }

    @Test
    void rejectsDatabaseAccessOutsideGrantedSchema() {
        ConnectorConfig forbiddenDatabase = new ConnectorConfig(
            "mysql",
            Map.of("host", MYSQL.getHost(),
                "port", Integer.toString(MYSQL.getMappedPort(3306)),
                "database", "mysql",
                "username", MYSQL.getUsername(),
                "sslMode", "DISABLED"),
            new ConnectorConfig.SecretReference("mysql-password"),
            Duration.ofSeconds(10));
        ConnectorException error = assertThrows(
            ConnectorException.class, () -> connector.testConnection(forbiddenDatabase));
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION, error.category());
    }

    private static MySqlDiscovery.MySqlColumn column(
        MySqlDiscovery.MySqlTable table, String name
    ) {
        return table.columns().stream()
            .filter(column -> name.equals(column.name()))
            .findFirst()
            .orElseThrow();
    }

    private ConnectorConfig config() {
        return new ConnectorConfig(
            "mysql",
            Map.of("host", MYSQL.getHost(),
                "port", Integer.toString(MYSQL.getMappedPort(3306)),
                "database", "dbbridge",
                "username", MYSQL.getUsername(),
                "sslMode", "DISABLED"),
            new ConnectorConfig.SecretReference("mysql-password"),
            Duration.ofSeconds(10));
    }
}
