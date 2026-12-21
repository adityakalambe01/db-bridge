package com.innodaredevil.dbbridge.engine.connector.cassandra;

import com.datastax.oss.driver.api.core.ConsistencyLevel;
import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.CqlSessionBuilder;
import com.datastax.oss.driver.api.core.DefaultConsistencyLevel;
import com.datastax.oss.driver.api.core.config.DefaultDriverOption;
import com.datastax.oss.driver.api.core.config.DriverConfigLoader;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

final class CassandraConfig {
    private static final Set<String> ALLOWED_OPTIONS = Set.of(
        "contactPoints", "host", "port", "keyspace", "localDatacenter",
        "username", "tls", "tlsMode", "tlsCAFile", "pageSize",
        "consistencyLevel", "table", "allowFullScan", "defaultTtlSeconds");

    private CassandraConfig() {}

    static Settings parse(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"cassandra".equals(config.connectorId())) {
            throw configuration("Config is not for the Cassandra provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key -> !ALLOWED_OPTIONS.contains(key))) {
            throw configuration("Cassandra config contains an unsupported option");
        }
        String rawHosts = options.getOrDefault("contactPoints", options.get("host"));
        if (rawHosts == null || rawHosts.isBlank()) {
            throw configuration("Cassandra 'contactPoints' (or 'host') is required");
        }
        List<String> contactPoints = new ArrayList<>();
        for (String part : rawHosts.split(",")) {
            String host = part.trim();
            if (!host.matches("[A-Za-z0-9._:\\[\\]-]{1,253}")) {
                throw configuration("Cassandra contact point contains invalid characters");
            }
            contactPoints.add(host);
        }
        int port = integer(options, "port", 9042);
        if (port < 1 || port > 65535) {
            throw configuration("Cassandra port is outside the valid range");
        }
        String keyspace = required(options, "keyspace");
        if (!isValidIdentifier(keyspace)) {
            throw configuration("Cassandra keyspace name is invalid");
        }
        String table = options.get("table");
        if (table != null && !table.isBlank() && !isValidIdentifier(table.trim())) {
            throw configuration("Cassandra table name is invalid");
        }
        String localDatacenter = required(options, "localDatacenter");
        String username = options.get("username");
        String password = null;
        if (username != null && !username.isBlank()) {
            if (config.secret() == null) {
                throw configuration("Cassandra password secret reference is required");
            }
            password = secretResolver.apply(config.secret().secretId());
            if (password == null || password.isEmpty()) {
                throw configuration("The referenced Cassandra secret is unavailable");
            }
        } else if (config.secret() != null) {
            throw configuration("Cassandra secret reference requires a username");
        }
        String legacyTls = options.get("tls");
        if (legacyTls != null
            && !Set.of("true", "false").contains(legacyTls.trim().toLowerCase(Locale.ROOT))) {
            throw configuration("Cassandra 'tls' must be true or false");
        }
        String tlsMode = options.getOrDefault("tlsMode",
            "true".equalsIgnoreCase(legacyTls) ? "REQUIRED" : "DISABLED")
            .trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DISABLED", "REQUIRED").contains(tlsMode)) {
            throw configuration("Cassandra tlsMode is unsupported");
        }
        boolean tlsEnabled = "REQUIRED".equals(tlsMode);
        String caFile = options.get("tlsCAFile");
        if (caFile != null && !caFile.isBlank() && !tlsEnabled) {
            throw configuration("Cassandra tlsCAFile requires tlsMode REQUIRED");
        }
        int pageSize = integer(options, "pageSize", 500);
        if (pageSize < 1 || pageSize > 5_000) {
            throw configuration("Cassandra pageSize must be between 1 and 5000");
        }
        ConsistencyLevel consistency = parseConsistency(
            options.getOrDefault("consistencyLevel", "LOCAL_QUORUM"));
        String rawFullScan = options.getOrDefault("allowFullScan", "false")
            .trim().toLowerCase(Locale.ROOT);
        if (!Set.of("true", "false").contains(rawFullScan)) {
            throw configuration("Cassandra 'allowFullScan' must be true or false");
        }
        boolean allowFullScan = Boolean.parseBoolean(rawFullScan);
        int defaultTtlSeconds = integer(options, "defaultTtlSeconds", 0);
        if (defaultTtlSeconds < 0) {
            throw configuration("Cassandra defaultTtlSeconds must not be negative");
        }
        Duration timeout = config.timeout() == null
            ? Duration.ofSeconds(10) : config.timeout();
        if (timeout.isNegative() || timeout.isZero()) {
            throw configuration("Cassandra timeout must be positive");
        }
        return new Settings(
            List.copyOf(contactPoints), port, keyspace,
            table == null || table.isBlank() ? null : table.trim(),
            localDatacenter, username == null ? null : username.trim(),
            password, tlsEnabled, caFile == null ? null : caFile.trim(),
            pageSize, consistency, allowFullScan, defaultTtlSeconds, timeout);
    }

    static CqlSession openSession(Settings settings) {
        DriverConfigLoader loader = DriverConfigLoader.programmaticBuilder()
            .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, settings.timeout())
            .withDuration(DefaultDriverOption.CONNECTION_CONNECT_TIMEOUT, settings.timeout())
            .withInt(DefaultDriverOption.REQUEST_PAGE_SIZE, settings.pageSize())
            .withString(DefaultDriverOption.REQUEST_CONSISTENCY, settings.consistency().name())
            .build();
        CqlSessionBuilder builder = CqlSession.builder()
            .withConfigLoader(loader)
            .withLocalDatacenter(settings.localDatacenter())
            .withKeyspace(settings.keyspace());
        for (String host : settings.contactPoints()) {
            builder.addContactPoint(new InetSocketAddress(host, settings.port()));
        }
        if (settings.username() != null && settings.password() != null) {
            builder.withAuthCredentials(settings.username(), settings.password());
        }
        if (settings.tlsEnabled()) {
            SSLContext ssl = settings.tlsCAFile() != null && !settings.tlsCAFile().isBlank()
                ? sslContext(settings.tlsCAFile()) : defaultSslContext();
            builder.withSslContext(ssl);
        }
        return builder.build();
    }

    static boolean isValidIdentifier(String name) {
        return name != null && name.matches("[A-Za-z][A-Za-z0-9_]{0,47}");
    }

    static String quoteIdentifier(String name) {
        if (!isValidIdentifier(name)) {
            throw configuration("Invalid Cassandra identifier");
        }
        return "\"" + name + "\"";
    }

    private static ConsistencyLevel parseConsistency(String value) {
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ONE", "LOCAL_ONE", "QUORUM", "LOCAL_QUORUM", "ALL")
            .contains(normalized)) {
            throw configuration("Cassandra consistencyLevel is unsupported");
        }
        return DefaultConsistencyLevel.valueOf(normalized);
    }

    private static SSLContext defaultSslContext() {
        try {
            return SSLContext.getDefault();
        } catch (GeneralSecurityException error) {
            throw configuration("Default TLS context could not be initialized");
        }
    }

    private static SSLContext sslContext(String caFile) {
        try (InputStream input = Files.newInputStream(Path.of(caFile))) {
            var cert = CertificateFactory.getInstance("X.509").generateCertificate(input);
            KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
            store.load(null, null);
            store.setCertificateEntry("cassandra-ca", cert);
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(store);
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, tmf.getTrustManagers(), null);
            return ctx;
        } catch (IOException | GeneralSecurityException | RuntimeException error) {
            throw new ConnectorException(
                ConnectorException.ErrorCategory.CONFIGURATION,
                "CASSANDRA_TLS_CA", false, "Cassandra tlsCAFile could not be loaded");
        }
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("Cassandra '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("Cassandra '" + name + "' must be an integer");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "CASSANDRA_CONFIG", false, detail);
    }

    static Function<String, String> environmentSecretResolver() {
        return secretId -> {
            String exact = System.getenv(secretId);
            if (exact != null) return exact;
            String normalized = secretId.toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "_");
            String prefixed = System.getenv("DBBRIDGE_SECRET_" + normalized);
            if (prefixed != null) return prefixed;
            return System.getProperty("dbbridge.secret." + secretId);
        };
    }

    record Settings(
        List<String> contactPoints, int port, String keyspace, String table,
        String localDatacenter, String username, String password,
        boolean tlsEnabled, String tlsCAFile, int pageSize,
        ConsistencyLevel consistency, boolean allowFullScan,
        int defaultTtlSeconds, Duration timeout
    ) {}
}
