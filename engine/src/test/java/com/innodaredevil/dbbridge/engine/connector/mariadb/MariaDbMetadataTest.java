package com.innodaredevil.dbbridge.engine.connector.mariadb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MariaDbMetadataTest {
    @Container
    private static final MariaDBContainer<?> MARIADB =
        new MariaDBContainer<>(MariaDbTestContainerImage.configured())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");

    private MariaDbConnector connector;

    @BeforeAll
    void createFeatureTables() throws Exception {
        connector = new MariaDbConnector(secretId ->
            "mariadb-password".equals(secretId) ? "dbbridge" : null);
        try (Connection connection = DriverManager.getConnection(
                MARIADB.getJdbcUrl(), MARIADB.getUsername(), MARIADB.getPassword())) {
            connection.createStatement().execute("""
                CREATE TABLE mariadb_features (
                  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
                  amount INT UNSIGNED NOT NULL,
                  event_date DATE,
                  base_value INT,
                  generated_value INT GENERATED ALWAYS AS (base_value * 2) STORED,
                  virtual_value INT GENERATED ALWAYS AS (base_value + 1) VIRTUAL,
                  label VARCHAR(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
                )
                """);
            connection.createStatement().execute("""
                CREATE TABLE user_events (
                  tenant_id INT NOT NULL,
                  event_id INT NOT NULL,
                  note VARCHAR(40),
                  PRIMARY KEY (tenant_id, event_id)
                )
                """);
            connection.createStatement().execute("""
                CREATE TABLE user_event_details (
                  id INT PRIMARY KEY,
                  tenant_id INT NOT NULL,
                  event_id INT NOT NULL,
                  FOREIGN KEY (tenant_id, event_id) REFERENCES user_events (tenant_id, event_id)
                )
                """);
            connection.createStatement().execute(
                "CREATE TABLE userXevents (other_id INT PRIMARY KEY)");
        }
    }

    @Test
    void discoversVersionSqlModeGeneratedColumnsAndCollations() {
        MariaDbDiscovery discovery = connector.discover(config("STRICT_TRANS_TABLES"));
        assertTrue(discovery.serverVersion().toLowerCase().contains("mariadb"));
        assertTrue(discovery.sqlMode().contains("STRICT_TRANS_TABLES"));

        MariaDbDiscovery.MariaDbTable table = discovery.tables().stream()
            .filter(candidate -> "mariadb_features".equals(candidate.name()))
            .findFirst()
            .orElseThrow();
        assertTrue(Boolean.TRUE.equals(column(table, "amount").vendorMetadata().get("unsigned")));
        assertTrue(column(table, "id").identity());
        assertEquals("DATE", column(table, "event_date").nativeType().toUpperCase());
        assertTrue(column(table, "generated_value").vendorMetadata()
            .get("generationExpression").toString().contains("base_value"));
        assertTrue(column(table, "virtual_value").vendorMetadata()
            .get("extra").toString().contains("VIRTUAL"));
        assertEquals("utf8mb4_bin",
            column(table, "label").vendorMetadata().get("collation"));
        assertEquals("utf8mb4",
            column(table, "label").vendorMetadata().get("characterSet"));

        MariaDbDiscovery.MariaDbTable events = discovery.tables().stream()
            .filter(candidate -> "user_events".equals(candidate.name()))
            .findFirst()
            .orElseThrow();
        assertEquals(3, events.columns().size());
        assertEquals(2, events.primaryKeys().size());

        MariaDbDiscovery.MariaDbTable details = discovery.tables().stream()
            .filter(candidate -> "user_event_details".equals(candidate.name()))
            .findFirst()
            .orElseThrow();
        assertEquals(2, details.constraints().size());
    }

    @Test
    void rejectsAccessOutsideGrantedDatabase() {
        ConnectorConfig forbidden = new ConnectorConfig(
            "mariadb",
            Map.of("host", MARIADB.getHost(),
                "port", Integer.toString(MARIADB.getMappedPort(3306)),
                "database", "mysql",
                "username", MARIADB.getUsername(),
                "sslMode", "disable"),
            new ConnectorConfig.SecretReference("mariadb-password"),
            Duration.ofSeconds(10));
        ConnectorException error = assertThrows(
            ConnectorException.class, () -> connector.testConnection(forbidden));
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION, error.category());
    }

    private static MariaDbDiscovery.MariaDbColumn column(
        MariaDbDiscovery.MariaDbTable table, String name
    ) {
        return table.columns().stream()
            .filter(column -> name.equals(column.name()))
            .findFirst()
            .orElseThrow();
    }

    private ConnectorConfig config(String sqlMode) {
        return new ConnectorConfig(
            "mariadb",
            Map.of("host", MARIADB.getHost(),
                "port", Integer.toString(MARIADB.getMappedPort(3306)),
                "database", "dbbridge",
                "username", MARIADB.getUsername(),
                "sslMode", "disable",
                "sqlMode", sqlMode),
            new ConnectorConfig.SecretReference("mariadb-password"),
            Duration.ofSeconds(10));
    }
}
