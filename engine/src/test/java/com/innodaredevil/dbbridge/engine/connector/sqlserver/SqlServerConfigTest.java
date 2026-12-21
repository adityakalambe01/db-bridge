package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SqlServerConfigTest {
    @Test
    void validatesSqlPasswordSettingsAndBuildsJdbcProperties() {
        ConnectorConfig config = new ConnectorConfig(
            "sqlserver",
            Map.of(
                "host", "db.example.local",
                "port", "1433",
                "database", "appdb",
                "schema", "sales",
                "authMode", "SQL_PASSWORD",
                "username", "reader",
                "encrypt", "strict",
                "trustServerCertificate", "false",
                "applicationName", "db-bridge-test"),
            new ConnectorConfig.SecretReference("mssql-secret"),
            Duration.ofSeconds(7));

        SqlServerConfig.ConnectionSettings settings =
            SqlServerConfig.settings(config, id -> "mssql-secret".equals(id) ? "s3cr3t" : null);

        assertEquals("jdbc:sqlserver://db.example.local:1433", settings.url());
        assertEquals("appdb", settings.database());
        assertEquals("sales", settings.schema());
        assertEquals("strict", settings.properties().getProperty("encrypt"));
        assertEquals("false", settings.properties().getProperty("trustServerCertificate"));
        assertEquals("cursor", settings.properties().getProperty("selectMethod"));
        assertEquals("reader", settings.properties().getProperty("user"));
        assertEquals("s3cr3t", settings.properties().getProperty("password"));
        assertEquals("db-bridge-test", settings.properties().getProperty("applicationName"));
    }

    @Test
    void supportsIntegratedAuthWithoutSecretReference() {
        ConnectorConfig config = new ConnectorConfig(
            "sqlserver",
            Map.of("host", "localhost", "database", "appdb", "authMode", "INTEGRATED"),
            null,
            Duration.ofSeconds(5));

        SqlServerConfig.ConnectionSettings settings =
            SqlServerConfig.settings(config, id -> null);

        assertEquals("true", settings.properties().getProperty("integratedSecurity"));
        assertFalse(settings.properties().containsKey("password"));

        ConnectorConfig integratedWithUser = new ConnectorConfig(
            "sqlserver",
            Map.of("host", "localhost", "database", "appdb",
                "authMode", "INTEGRATED", "username", "sa"),
            null,
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> SqlServerConfig.settings(integratedWithUser, id -> null));

        ConnectorConfig integratedWithSecret = new ConnectorConfig(
            "sqlserver",
            Map.of("host", "localhost", "database", "appdb", "authMode", "INTEGRATED"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> SqlServerConfig.settings(integratedWithSecret, id -> "pw"));
    }

    @Test
    void rejectsStrictEncryptionWithTrustServerCertificate() {
        ConnectorConfig strictTrust = new ConnectorConfig(
            "sqlserver",
            Map.of("host", "localhost", "database", "appdb", "username", "u",
                "encrypt", "strict", "trustServerCertificate", "true"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> SqlServerConfig.settings(strictTrust, id -> "pw"));
    }

    @Test
    void rejectsInvalidOptionsPortsAndEncryptionModes() {
        ConnectorConfig badOption = new ConnectorConfig(
            "sqlserver",
            Map.of("host", "localhost", "database", "appdb", "username", "u", "extra", "1"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> SqlServerConfig.settings(badOption, id -> "pw"));

        ConnectorConfig badPort = new ConnectorConfig(
            "sqlserver",
            Map.of("host", "localhost", "port", "70000", "database", "appdb", "username", "u"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> SqlServerConfig.settings(badPort, id -> "pw"));

        ConnectorConfig badEncrypt = new ConnectorConfig(
            "sqlserver",
            Map.of("host", "localhost", "database", "appdb", "username", "u", "encrypt", "none"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> SqlServerConfig.settings(badEncrypt, id -> "pw"));
    }

    @Test
    void quotesIdentifiersAndBuildsOffsetFetchPagingSql() {
        assertEquals("[a]]b]", SqlServerIdentifiers.quote("a]b"));
        assertEquals("[dbo].[Order Details]",
            SqlServerIdentifiers.qualified("dbo", "Order Details"));
        assertEquals(
            "SELECT * FROM [sales].[orders] ORDER BY [id], [created_at]"
                + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
            SqlServerIdentifiers.pagedSelectSql("sales", "orders", List.of("id", "created_at")));
        assertThrows(ConnectorException.class,
            () -> SqlServerIdentifiers.pagedSelectSql("dbo", "orders", List.of()));
    }

    @Test
    void emitsStructuredWarningsForSpatialClrSpecialAndTemporalConstructs() {
        Optional<SqlServerDiscovery.TypeWarning> spatial =
            SqlServerTypeSupport.inspectColumnType("dbo", "geo", "shape", "geography", false);
        assertTrue(spatial.isPresent());
        assertEquals("SQLSERVER_UNSUPPORTED_SPATIAL", spatial.get().code());

        Optional<SqlServerDiscovery.TypeWarning> clr =
            SqlServerTypeSupport.inspectColumnType("dbo", "org", "path", "hierarchyid", false);
        assertTrue(clr.isPresent());
        assertEquals("SQLSERVER_UNSUPPORTED_CLR", clr.get().code());

        Optional<SqlServerDiscovery.TypeWarning> assembly =
            SqlServerTypeSupport.inspectColumnType("dbo", "ext", "val", "CustomType", true);
        assertTrue(assembly.isPresent());
        assertEquals("SQLSERVER_UNSUPPORTED_CLR", assembly.get().code());

        Optional<SqlServerDiscovery.TypeWarning> temporal =
            SqlServerTypeSupport.inspectTemporalTable("dbo", "audit", 2);
        assertTrue(temporal.isPresent());
        assertEquals("SQLSERVER_TEMPORAL_TABLE", temporal.get().code());
        assertTrue(SqlServerTypeSupport.inspectTemporalTable("dbo", "plain", 0).isEmpty());
    }

    @Test
    void mapsSqlServerErrorsWithoutLeakingDetails() {
        ConnectorException auth = SqlServerErrors.sqlError(
            new SQLException("Login failed for user 'secret-user'", "S0001", 18456));
        assertEquals(ConnectorException.ErrorCategory.AUTHENTICATION, auth.category());
        assertEquals("SQL Server operation failed", auth.getMessage());

        ConnectorException authz = SqlServerErrors.sqlError(
            new SQLException("SELECT permission denied", "S0001", 229));
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION, authz.category());

        ConnectorException deadlock = SqlServerErrors.sqlError(
            new SQLException("deadlock victim", "40001", 1205));
        assertTrue(deadlock.retryable());
    }
}
