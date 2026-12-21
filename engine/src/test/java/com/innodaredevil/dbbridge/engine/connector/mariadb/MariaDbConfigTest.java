package com.innodaredevil.dbbridge.engine.connector.mariadb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MariaDbConfigTest {
    @Test
    void validatesSettingsAndBuildsMariaDbJdbcProperties() {
        ConnectorConfig config = new ConnectorConfig(
            "mariadb",
            Map.of(
                "host", "maria.example.local",
                "port", "3307",
                "database", "appdb",
                "username", "reader",
                "sslMode", "verify-full",
                "serverSslCert", "/etc/ssl/mariadb-ca.pem",
                "sqlMode", "STRICT_TRANS_TABLES,NO_ZERO_DATE"),
            new ConnectorConfig.SecretReference("maria-secret"),
            Duration.ofSeconds(8));

        MariaDbConfig.ConnectionSettings settings =
            MariaDbConfig.settings(config, id -> "maria-secret".equals(id) ? "s3cr3t" : null);

        assertEquals("jdbc:mariadb://maria.example.local:3307/appdb", settings.url());
        assertEquals("appdb", settings.database());
        assertEquals("verify-full", settings.properties().getProperty("sslMode"));
        assertEquals("/etc/ssl/mariadb-ca.pem",
            settings.properties().getProperty("serverSslCert"));
        assertEquals("sql_mode='STRICT_TRANS_TABLES,NO_ZERO_DATE'",
            settings.properties().getProperty("sessionVariables"));
        assertEquals("reader", settings.properties().getProperty("user"));
        assertEquals("s3cr3t", settings.properties().getProperty("password"));
    }

    @Test
    void rejectsMysqlSslModeNamesUnsupportedOptionsAndInjectedSqlMode() {
        ConnectorConfig mysqlSsl = new ConnectorConfig(
            "mariadb",
            Map.of("host", "localhost", "database", "appdb",
                "username", "u", "sslMode", "PREFERRED"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> MariaDbConfig.settings(mysqlSsl, id -> "pw"));

        ConnectorConfig badSqlMode = new ConnectorConfig(
            "mariadb",
            Map.of("host", "localhost", "database", "appdb",
                "username", "u", "sqlMode", "STRICT_TRANS_TABLES'; DROP TABLE x; --"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> MariaDbConfig.settings(badSqlMode, id -> "pw"));

        ConnectorConfig badOption = new ConnectorConfig(
            "mariadb",
            Map.of("host", "localhost", "database", "appdb",
                "username", "u", "unknownOpt", "1"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> MariaDbConfig.settings(badOption, id -> "pw"));

        ConnectorConfig malformedSqlMode = new ConnectorConfig(
            "mariadb",
            Map.of("host", "localhost", "database", "appdb",
                "username", "u", "sqlMode", "STRICT_TRANS_TABLES,"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> MariaDbConfig.settings(malformedSqlMode, id -> "pw"));

        ConnectorConfig certWithDisable = new ConnectorConfig(
            "mariadb",
            Map.of("host", "localhost", "database", "appdb",
                "username", "u", "sslMode", "disable",
                "serverSslCert", "/etc/ssl/mariadb-ca.pem"),
            new ConnectorConfig.SecretReference("s"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class,
            () -> MariaDbConfig.settings(certWithDisable, id -> "pw"));
    }

    @Test
    void quotesIdentifiersWithBackticks() {
        assertEquals("`a``b`", MariaDbIdentifiers.quote("a`b"));
        assertEquals("`appdb`.`order items`",
            MariaDbIdentifiers.qualified("appdb", "order items"));
        assertThrows(ConnectorException.class, () -> MariaDbIdentifiers.quote(" "));
    }

    @Test
    void mapsMariaDbErrorsWithoutLeakingDetails() {
        ConnectorException auth = MariaDbErrors.sqlError(
            new SQLException("Access denied for user 'secret-user'", "28000", 1045));
        assertEquals(ConnectorException.ErrorCategory.AUTHENTICATION, auth.category());
        assertEquals("MariaDB operation failed", auth.getMessage());

        ConnectorException authz = MariaDbErrors.sqlError(
            new SQLException("SELECT command denied", "42000", 1142));
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION, authz.category());

        ConnectorException deadlock = MariaDbErrors.sqlError(
            new SQLException("Deadlock found", "40001", 1213));
        assertTrue(deadlock.retryable());
    }
}
