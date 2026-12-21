package com.innodaredevil.dbbridge.engine.connector.redis;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.SslOptions;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.net.ssl.TrustManagerFactory;

final class RedisConfig {
    private static final Set<String> ALLOWED_OPTIONS = Set.of(
        "host", "port", "database", "username", "tls", "tlsMode", "tlsCAFile",
        "keyPattern", "scanCount", "overwritePolicy", "ttlPolicy");

    private RedisConfig() {}

    static Settings parse(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"redis".equals(config.connectorId())) {
            throw configuration("Config is not for the Redis provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key -> !ALLOWED_OPTIONS.contains(key))) {
            throw configuration("Redis config contains an unsupported option");
        }
        String host = required(options, "host");
        if (!host.matches("[A-Za-z0-9._:\\[\\]-]{1,253}")) {
            throw configuration("Redis host contains invalid characters");
        }
        int port = integer(options, "port", 6379);
        if (port < 1 || port > 65535) {
            throw configuration("Redis port is outside the valid range");
        }
        int database = integer(options, "database", 0);
        if (database < 0 || database > 15) {
            throw configuration("Redis database index must be between 0 and 15");
        }
        String username = options.get("username");
        String password = null;
        if (config.secret() != null) {
            password = secretResolver.apply(config.secret().secretId());
            if (password == null || password.isEmpty()) {
                throw configuration("The referenced Redis secret is unavailable");
            }
        } else if (username != null && !username.isBlank()) {
            throw configuration("Redis password secret reference is required with username");
        }
        String legacyTls = options.get("tls");
        if (legacyTls != null
            && !Set.of("true", "false").contains(legacyTls.trim().toLowerCase(Locale.ROOT))) {
            throw configuration("Redis 'tls' must be true or false");
        }
        String tlsMode = options.getOrDefault("tlsMode",
            "true".equalsIgnoreCase(legacyTls) ? "REQUIRED" : "DISABLED")
            .trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DISABLED", "REQUIRED").contains(tlsMode)) {
            throw configuration("Redis tlsMode is unsupported");
        }
        boolean tlsEnabled = "REQUIRED".equals(tlsMode);
        String caFile = options.get("tlsCAFile");
        if (caFile != null && !caFile.isBlank() && !tlsEnabled) {
            throw configuration("Redis tlsCAFile requires tlsMode REQUIRED");
        }
        String keyPattern = options.getOrDefault("keyPattern", "*").trim();
        if (keyPattern.isEmpty() || keyPattern.length() > 512) {
            throw configuration("Redis keyPattern must be between 1 and 512 characters");
        }
        int scanCount = integer(options, "scanCount", 100);
        if (scanCount < 1 || scanCount > 10_000) {
            throw configuration("Redis scanCount must be between 1 and 10000");
        }
        OverwritePolicy overwritePolicy = parseOverwrite(
            options.getOrDefault("overwritePolicy", "OVERWRITE"));
        TtlPolicy ttlPolicy = parseTtl(
            options.getOrDefault("ttlPolicy", "PRESERVE"));
        Duration timeout = config.timeout() == null
            ? Duration.ofSeconds(10) : config.timeout();
        if (timeout.isNegative() || timeout.isZero()) {
            throw configuration("Redis timeout must be positive");
        }
        return new Settings(
            host, port, database, username == null ? null : username.trim(),
            password, tlsEnabled, caFile == null ? null : caFile.trim(),
            keyPattern, scanCount, overwritePolicy, ttlPolicy, timeout);
    }

    static RedisClient createClient(Settings settings) {
        RedisURI.Builder uriBuilder = RedisURI.builder()
            .withHost(settings.host())
            .withPort(settings.port())
            .withDatabase(settings.database())
            .withTimeout(settings.timeout())
            .withSsl(settings.tlsEnabled())
            .withVerifyPeer(settings.tlsEnabled());
        if (settings.password() != null) {
            if (settings.username() != null && !settings.username().isBlank()) {
                uriBuilder.withAuthentication(
                    settings.username(), settings.password().toCharArray());
            } else {
                uriBuilder.withPassword(settings.password().toCharArray());
            }
        }
        RedisClient client = RedisClient.create(uriBuilder.build());
        try {
            ClientOptions.Builder clientOptions = ClientOptions.builder()
                .autoReconnect(false);
            if (settings.tlsEnabled() && settings.tlsCAFile() != null
                && !settings.tlsCAFile().isBlank()) {
                File trustFile = new File(settings.tlsCAFile());
                if (!trustFile.isFile()) {
                    throw configuration("Redis tlsCAFile does not exist");
                }
                clientOptions.sslOptions(buildSslOptions(trustFile));
            }
            client.setOptions(clientOptions.build());
            return client;
        } catch (RuntimeException error) {
            client.shutdown();
            throw error;
        }
    }

    private static SslOptions buildSslOptions(File trustFile) {
        String lower = trustFile.getName().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pem") || lower.endsWith(".crt") || lower.endsWith(".cer")) {
            try (InputStream input = Files.newInputStream(Path.of(trustFile.getPath()))) {
                var certificate = CertificateFactory.getInstance("X.509")
                    .generateCertificate(input);
                KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
                trustStore.load(null, null);
                trustStore.setCertificateEntry("redis-ca", certificate);
                TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
                trustManagers.init(trustStore);
                return SslOptions.builder()
                    .jdkSslProvider()
                    .trustManager(trustManagers)
                    .build();
            } catch (IOException | GeneralSecurityException | RuntimeException error) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.CONFIGURATION,
                    "REDIS_TLS_CA", false,
                    "Redis PEM tlsCAFile could not be loaded");
            }
        }
        return SslOptions.builder()
            .jdkSslProvider()
            .truststore(trustFile)
            .build();
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("Redis '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("Redis '" + name + "' must be an integer");
        }
    }

    private static OverwritePolicy parseOverwrite(String value) {
        try {
            return OverwritePolicy.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw configuration("Redis overwritePolicy is unsupported");
        }
    }

    private static TtlPolicy parseTtl(String value) {
        try {
            return TtlPolicy.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw configuration("Redis ttlPolicy is unsupported");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "REDIS_CONFIG", false, detail);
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

    enum OverwritePolicy {
        OVERWRITE,
        SKIP_EXISTING,
        FAIL_ON_CONFLICT
    }

    enum TtlPolicy {
        PRESERVE,
        DROP
    }

    record Settings(
        String host, int port, int database, String username, String password,
        boolean tlsEnabled, String tlsCAFile, String keyPattern, int scanCount,
        OverwritePolicy overwritePolicy, TtlPolicy ttlPolicy, Duration timeout
    ) {}
}
