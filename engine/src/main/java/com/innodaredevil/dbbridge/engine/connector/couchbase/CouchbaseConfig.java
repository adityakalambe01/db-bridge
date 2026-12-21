package com.innodaredevil.dbbridge.engine.connector.couchbase;

import com.couchbase.client.core.env.SecurityConfig;
import com.couchbase.client.java.Cluster;
import com.couchbase.client.java.ClusterOptions;
import com.couchbase.client.java.env.ClusterEnvironment;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

final class CouchbaseConfig {
    private static final Set<String> ALLOWED_OPTIONS = Set.of(
        "connectionString", "bucket", "scope", "collection", "username",
        "tlsMode", "tlsCAFile", "pageSize", "conflictPolicy");

    private CouchbaseConfig() {}

    static Settings parse(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"couchbase".equals(config.connectorId())) {
            throw configuration("Config is not for the Couchbase provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key -> !ALLOWED_OPTIONS.contains(key))) {
            throw configuration("Couchbase config contains an unsupported option");
        }
        String connectionString = required(options, "connectionString");
        if (!connectionString.startsWith("couchbase://")
            && !connectionString.startsWith("couchbases://")) {
            throw configuration(
                "Couchbase connectionString must use couchbase:// or couchbases://");
        }
        String bucket = required(options, "bucket");
        if (!isValidIdentifier(bucket)) {
            throw configuration("Couchbase bucket name is invalid");
        }
        String scope = options.getOrDefault("scope", "_default").trim();
        String collection = options.getOrDefault("collection", "_default").trim();
        if (!isValidIdentifier(scope) || !isValidIdentifier(collection)) {
            throw configuration("Couchbase scope or collection name is invalid");
        }
        String username = required(options, "username");
        if (config.secret() == null) {
            throw configuration("Couchbase password secret reference is required");
        }
        String password = secretResolver.apply(config.secret().secretId());
        if (password == null || password.isEmpty()) {
            throw configuration("The referenced Couchbase secret is unavailable");
        }
        String tlsMode = options.getOrDefault("tlsMode",
            connectionString.startsWith("couchbases://") ? "REQUIRED" : "DISABLED")
            .trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DISABLED", "REQUIRED").contains(tlsMode)) {
            throw configuration("Couchbase tlsMode is unsupported");
        }
        boolean tlsEnabled = "REQUIRED".equals(tlsMode);
        if (tlsEnabled && !connectionString.startsWith("couchbases://")) {
            throw configuration("Couchbase tlsMode REQUIRED requires couchbases:// scheme");
        }
        if (!tlsEnabled && connectionString.startsWith("couchbases://")) {
            throw configuration("Couchbase couchbases:// scheme requires tlsMode REQUIRED");
        }
        String caFile = options.get("tlsCAFile");
        if (caFile != null && !caFile.isBlank() && !tlsEnabled) {
            throw configuration("Couchbase tlsCAFile requires tlsMode REQUIRED");
        }
        int pageSize = integer(options, "pageSize", 200);
        if (pageSize < 1 || pageSize > 5_000) {
            throw configuration("Couchbase pageSize must be between 1 and 5000");
        }
        ConflictPolicy conflictPolicy = parseConflict(
            options.getOrDefault("conflictPolicy", "UPSERT"));
        Duration timeout = config.timeout() == null
            ? Duration.ofSeconds(10) : config.timeout();
        if (timeout.isNegative() || timeout.isZero()) {
            throw configuration("Couchbase timeout must be positive");
        }
        return new Settings(
            connectionString, bucket, scope, collection, username, password,
            tlsEnabled, caFile == null ? null : caFile.trim(),
            pageSize, conflictPolicy, timeout);
    }

    static ClusterSession openCluster(Settings settings) {
        ClusterEnvironment.Builder envBuilder = ClusterEnvironment.builder()
            .timeoutConfig(tc -> tc
                .kvTimeout(settings.timeout())
                .queryTimeout(settings.timeout())
                .connectTimeout(settings.timeout()));
        if (settings.tlsEnabled()) {
            SecurityConfig.Builder security = SecurityConfig.builder()
                .enableTls(true)
                .enableHostnameVerification(true);
            if (settings.tlsCAFile() != null && !settings.tlsCAFile().isBlank()) {
                Path caPath = Path.of(settings.tlsCAFile());
                if (!Files.isRegularFile(caPath)) {
                    throw configuration("Couchbase tlsCAFile does not exist");
                }
                security.trustCertificate(caPath);
            }
            envBuilder.securityConfig(security);
        }
        ClusterEnvironment env = envBuilder.build();
        try {
            ClusterOptions options = ClusterOptions
                .clusterOptions(settings.username(), settings.password())
                .environment(env);
            Cluster cluster = Cluster.connect(settings.connectionString(), options);
            return new ClusterSession(cluster, env);
        } catch (RuntimeException error) {
            env.shutdown();
            throw error;
        }
    }

    static boolean isValidIdentifier(String name) {
        return name != null && name.matches("[A-Za-z0-9_.-]{1,251}");
    }

    static String quoteIdentifier(String name) {
        if (!isValidIdentifier(name)) {
            throw configuration("Invalid Couchbase identifier");
        }
        return "`" + name + "`";
    }

    private static ConflictPolicy parseConflict(String value) {
        try {
            return ConflictPolicy.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw configuration("Couchbase conflictPolicy is unsupported");
        }
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("Couchbase '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("Couchbase '" + name + "' must be an integer");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "COUCHBASE_CONFIG", false, detail);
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

    enum ConflictPolicy {
        UPSERT,
        INSERT_ONLY
    }

    record Settings(
        String connectionString, String bucket, String scope, String collection,
        String username, String password, boolean tlsEnabled, String tlsCAFile,
        int pageSize, ConflictPolicy conflictPolicy, Duration timeout
    ) {}

    record ClusterSession(Cluster cluster, ClusterEnvironment environment)
        implements AutoCloseable {
        @Override
        public void close() {
            try {
                cluster.disconnect();
            } finally {
                environment.shutdown();
            }
        }
    }
}
