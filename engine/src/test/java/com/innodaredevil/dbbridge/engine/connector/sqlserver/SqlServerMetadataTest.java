package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.MSSQLServerContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SqlServerMetadataTest {
    @Container
    private static final MSSQLServerContainer<?> SQL_SERVER =
        new MSSQLServerContainer<>(SqlServerTestContainerImage.configured())
            .acceptLicense();

    private SqlServerConnector connector;

    @BeforeAll
    void createFeatureTable() throws Exception {
        connector = new SqlServerConnector(
            secretId -> "mssql-password".equals(secretId) ? SQL_SERVER.getPassword() : null);
        try (Connection connection = DriverManager.getConnection(
                SQL_SERVER.getJdbcUrl(), SQL_SERVER.getUsername(), SQL_SERVER.getPassword())) {
            connection.createStatement().execute("""
                CREATE TABLE dbo.sqlserver_features (
                  id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                  external_id UNIQUEIDENTIFIER NOT NULL DEFAULT NEWID(),
                  amount DECIMAL(18, 4) NOT NULL,
                  event_date DATE,
                  base_value INT,
                  computed_value AS (base_value * 2) PERSISTED,
                  geo_point GEOGRAPHY NULL,
                  org_path HIERARCHYID NULL
                )
                """);
            connection.createStatement().execute("""
                CREATE TABLE dbo.user_events (
                  tenant_id INT NOT NULL,
                  event_id INT NOT NULL,
                  [order] NVARCHAR(40),
                  CONSTRAINT custom_events_pk PRIMARY KEY (tenant_id, event_id)
                )
                """);
            connection.createStatement().execute("""
                CREATE TABLE dbo.userXevents (
                  other_id INT NOT NULL PRIMARY KEY
                )
                """);
            connection.createStatement().execute("""
                CREATE TABLE dbo.temporal_audit (
                  id INT NOT NULL PRIMARY KEY,
                  payload NVARCHAR(100),
                  valid_from DATETIME2 GENERATED ALWAYS AS ROW START NOT NULL,
                  valid_to DATETIME2 GENERATED ALWAYS AS ROW END NOT NULL,
                  PERIOD FOR SYSTEM_TIME (valid_from, valid_to)
                ) WITH (SYSTEM_VERSIONING = ON (HISTORY_TABLE = dbo.temporal_audit_history))
                """);
        }
    }

    @Test
    void discoversIdentityComputedGuidAndUnsupportedTypeWarnings() {
        SqlServerDiscovery discovery = connector.discover(config());
        SqlServerDiscovery.SqlServerTable table = findTable(discovery, "sqlserver_features");

        assertTrue(column(table, "id").identity());
        assertTrue(column(table, "computed_value").computed());
        assertEquals("uniqueidentifier",
            column(table, "external_id").nativeType().toLowerCase());
        assertEquals("date", column(table, "event_date").nativeType().toLowerCase());
        assertTrue(discovery.warnings().stream()
            .anyMatch(warning -> "SQLSERVER_UNSUPPORTED_SPATIAL".equals(warning.code())
                && "geo_point".equals(warning.column())));
        assertTrue(discovery.warnings().stream()
            .anyMatch(warning -> "SQLSERVER_UNSUPPORTED_CLR".equals(warning.code())
                && "org_path".equals(warning.column())));
        assertTrue(discovery.warnings().stream()
            .anyMatch(warning -> "SQLSERVER_TEMPORAL_TABLE".equals(warning.code())
                && "temporal_audit".equals(warning.table())));
    }

    @Test
    void discoversCustomCompositePrimaryKeyAndIsolatesWildcardNames() {
        SqlServerDiscovery discovery = connector.discover(config());
        SqlServerDiscovery.SqlServerTable events = findTable(discovery, "user_events");

        assertEquals(2, events.primaryKeys().size());
        assertEquals(3, events.columns().size());
        assertTrue(events.columns().stream().anyMatch(c -> "order".equals(c.name())));
        assertTrue(events.indexes().stream()
            .anyMatch(index -> "custom_events_pk".equals(index.name()) && index.primary()));
        assertTrue(events.indexes().stream()
            .noneMatch(index -> "other_id".equals(index.column())));
    }

    private static SqlServerDiscovery.SqlServerTable findTable(
        SqlServerDiscovery discovery, String name
    ) {
        return discovery.tables().stream()
            .filter(candidate -> name.equals(candidate.name()))
            .findFirst()
            .orElseThrow();
    }

    private static SqlServerDiscovery.SqlServerColumn column(
        SqlServerDiscovery.SqlServerTable table, String name
    ) {
        return table.columns().stream()
            .filter(column -> name.equals(column.name()))
            .findFirst()
            .orElseThrow();
    }

    private ConnectorConfig config() {
        return new ConnectorConfig(
            "sqlserver",
            Map.of("host", SQL_SERVER.getHost(),
                "port", Integer.toString(SQL_SERVER.getMappedPort(1433)),
                "database", "master",
                "schema", "dbo",
                "username", SQL_SERVER.getUsername(),
                "encrypt", "false",
                "trustServerCertificate", "true"),
            new ConnectorConfig.SecretReference("mssql-password"),
            Duration.ofSeconds(10));
    }
}
