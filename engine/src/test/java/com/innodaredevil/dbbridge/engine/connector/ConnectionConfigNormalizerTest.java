package com.innodaredevil.dbbridge.engine.connector;

import java.time.Duration;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConnectionConfigNormalizerTest {
    @Test
    void parsesPostgresqlUriWithoutPersistingCredentials() {
        ConnectorConfig config = ConnectionConfigNormalizer.fromUri(
            "postgresql://migration-user@example.com:5432/app",
            "postgres.password",
            Duration.ofSeconds(10));
        assertEquals("postgresql", config.connectorId());
        assertEquals("example.com", config.options().get("host"));
        assertEquals("5432", config.options().get("port"));
        assertEquals("app", config.options().get("database"));
        assertEquals("postgres.password", config.secret().secretId());
        assertEquals("postgresql://migration-user:***@example.com",
            ConnectionSecretRedactor.redact(
                "postgresql://migration-user:password@example.com"));
    }

    @Test
    void rejectsPasswordsEmbeddedInUri() {
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "postgresql://migration-user:password@example.com/app",
                "postgres.password",
                Duration.ofSeconds(10)));
    }

    @Test
    void rejectsPercentEncodedCredentials() {
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "postgresql://user%3Apassword@example.com/app",
                "postgres.password",
                Duration.ofSeconds(10)));
    }

    @Test
    void rejectsUnsupportedScheme() {
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "ftp://example.com/data",
                null,
                Duration.ofSeconds(10)));
    }

    @Test
    void rejectsUnsupportedMongoDbSrvScheme() {
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "mongodb+srv://cluster.example.com/app",
                "mongo.password",
                Duration.ofSeconds(10)));
    }

    @Test
    void rejectsPrivateDestination() {
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "postgresql://127.0.0.1:5432/app",
                "postgres.password",
                Duration.ofSeconds(10)));
    }

    @Test
    void rejectsPrivateResolvedAddresses() throws UnknownHostException {
        System.clearProperty("dbbridge.destination.allowlist");
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.validateHost(
                "postgresql",
                "database.example.test",
                hostname -> List.of(InetAddress.getByName("10.20.30.40"))));
    }

    @Test
    void acceptsAllowlistedPrivateAddress() throws UnknownHostException {
        System.setProperty("dbbridge.destination.allowlist", "10.20.30.40");
        try {
            ConnectionConfigNormalizer.validateHost(
                "postgresql",
                "database.example.test",
                hostname -> List.of(InetAddress.getByName("10.20.30.40")));
        } finally {
            System.clearProperty("dbbridge.destination.allowlist");
        }
    }

    @Test
    void rejectsIpv6PrivateLiteral() {
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.validateHost(
                "postgresql", "fd00::1234"));
    }

    @Test
    void rejectsPrivateStoredConfigAtRuntime() {
        System.clearProperty("dbbridge.destination.allowlist");
        ConnectionConfigNormalizer.setDestinationAllowlist("");
        ConnectorConfig config = new ConnectorConfig(
            "postgresql",
            java.util.Map.of(
                "host", "127.0.0.1",
                "database", "app",
                "username", "migration"),
            new ConnectorConfig.SecretReference("postgres.password"),
            Duration.ofSeconds(10));
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.validateConfig(config));
    }

    @Test
    void pinsResolvedAddressIntoRuntimeConfig() throws UnknownHostException {
        System.setProperty("dbbridge.destination.allowlist", "203.0.113.10");
        try {
            ConnectorConfig config = new ConnectorConfig(
                "postgresql",
                java.util.Map.of(
                    "host", "database.example.test",
                    "database", "app",
                    "username", "migration"),
                new ConnectorConfig.SecretReference("postgres.password"),
                Duration.ofSeconds(10));
            ConnectorConfig pinned = ConnectionConfigNormalizer.validateConfig(
                config,
                hostname -> List.of(InetAddress.getByName("203.0.113.10")));
            assertEquals("203.0.113.10", pinned.options().get("host"));
        } finally {
            System.clearProperty("dbbridge.destination.allowlist");
        }
    }

    @Test
    void parsesMssqlUriAndRejectsPinningWithSqlServerHostnameVerification() {
        ConnectorConfig config = ConnectionConfigNormalizer.fromUri(
            "mssql://reader@example.com/appdb",
            "mssql.password",
            Duration.ofSeconds(10));
        assertEquals("sqlserver", config.connectorId());
        assertEquals("1433", config.options().get("port"));
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.validateConfig(config));
    }

    @Test
    void parsesMariaDbUriAndRejectsPinningWithDefaultVerifyFullTls() {
        ConnectorConfig config = ConnectionConfigNormalizer.fromUri(
            "mariadb://reader@example.com/appdb",
            "mariadb.password",
            Duration.ofSeconds(10));
        assertEquals("mariadb", config.connectorId());
        assertEquals("3306", config.options().get("port"));
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.validateConfig(config));
    }
}
