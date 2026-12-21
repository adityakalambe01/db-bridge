package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

final class CouchDbConfig {
    private static final Set<String> ALLOWED_OPTIONS = Set.of(
        "host", "port", "database", "username", "tls", "tlsMode", "tlsCAFile",
        "pageSize", "attachmentPolicy", "revisionPolicy", "conflictPolicy");

    private CouchDbConfig() {}

    static Settings parse(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"couchdb".equals(config.connectorId())) {
            throw configuration("Config is not for the CouchDB provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key -> !ALLOWED_OPTIONS.contains(key))) {
            throw configuration("CouchDB config contains an unsupported option");
        }
        String host = required(options, "host");
        if (!host.matches("[A-Za-z0-9._:\\[\\]-]{1,253}")) {
            throw configuration("CouchDB host contains invalid characters");
        }
        int port = integer(options, "port", 5984);
        if (port < 1 || port > 65535) {
            throw configuration("CouchDB port is outside the valid range");
        }
        String database = required(options, "database");
        if (!isValidDatabaseName(database)) {
            throw configuration("CouchDB database name is invalid");
        }
        String username = options.get("username");
        String authHeader = null;
        if (username != null && !username.isBlank()) {
            if (config.secret() == null) {
                throw configuration("CouchDB password secret reference is required");
            }
            String password = secretResolver.apply(config.secret().secretId());
            if (password == null || password.isEmpty()) {
                throw configuration("The referenced CouchDB secret is unavailable");
            }
            String raw = username.trim() + ":" + password;
            authHeader = "Basic " + Base64.getEncoder()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        } else if (config.secret() != null) {
            throw configuration("CouchDB secret reference requires a username");
        }
        String legacyTls = options.get("tls");
        if (legacyTls != null
            && !Set.of("true", "false").contains(legacyTls.trim().toLowerCase(Locale.ROOT))) {
            throw configuration("CouchDB 'tls' must be true or false");
        }
        String tlsMode = options.getOrDefault("tlsMode",
            "true".equalsIgnoreCase(legacyTls) ? "REQUIRED" : "DISABLED")
            .trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DISABLED", "REQUIRED").contains(tlsMode)) {
            throw configuration("CouchDB tlsMode is unsupported");
        }
        boolean tlsEnabled = "REQUIRED".equals(tlsMode);
        String caFile = options.get("tlsCAFile");
        if (caFile != null && !caFile.isBlank() && !tlsEnabled) {
            throw configuration("CouchDB tlsCAFile requires tlsMode REQUIRED");
        }
        int pageSize = integer(options, "pageSize", 200);
        if (pageSize < 1 || pageSize > 10_000) {
            throw configuration("CouchDB pageSize must be between 1 and 10000");
        }
        AttachmentPolicy attachmentPolicy = parseEnum(
            AttachmentPolicy.class,
            options.getOrDefault("attachmentPolicy", "OMIT"),
            "attachmentPolicy");
        RevisionPolicy revisionPolicy = parseEnum(
            RevisionPolicy.class,
            options.getOrDefault("revisionPolicy", "STRIP_REV"),
            "revisionPolicy");
        ConflictPolicy conflictPolicy = parseEnum(
            ConflictPolicy.class,
            options.getOrDefault("conflictPolicy", "FAIL_ON_CONFLICT"),
            "conflictPolicy");
        Duration timeout = config.timeout() == null
            ? Duration.ofSeconds(10) : config.timeout();
        if (timeout.isNegative() || timeout.isZero()) {
            throw configuration("CouchDB timeout must be positive");
        }
        String scheme = tlsEnabled ? "https" : "http";
        String authority = host.contains(":") && !host.startsWith("[")
            ? "[" + host + "]" : host;
        URI baseUri = URI.create(scheme + "://" + authority + ":" + port);
        return new Settings(
            baseUri, database, authHeader, tlsEnabled,
            caFile == null ? null : caFile.trim(),
            pageSize, attachmentPolicy, revisionPolicy, conflictPolicy, timeout);
    }

    static HttpClient createClient(Settings settings) {
        HttpClient.Builder builder = HttpClient.newBuilder()
            .connectTimeout(settings.timeout())
            .followRedirects(HttpClient.Redirect.NEVER);
        if (settings.tlsEnabled() && settings.tlsCAFile() != null
            && !settings.tlsCAFile().isBlank()) {
            builder.sslContext(sslContext(settings.tlsCAFile()));
        }
        return builder.build();
    }

    static boolean isValidDatabaseName(String name) {
        return name.matches("[a-z][a-z0-9_$()+/-]{0,127}");
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("CouchDB '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("CouchDB '" + name + "' must be an integer");
        }
    }

    private static <E extends Enum<E>> E parseEnum(
        Class<E> type, String value, String optionName
    ) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw configuration("CouchDB " + optionName + " is unsupported");
        }
    }

    private static SSLContext sslContext(String caFile) {
        try (InputStream input = Files.newInputStream(Path.of(caFile))) {
            var certificate = CertificateFactory.getInstance("X.509")
                .generateCertificate(input);
            KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
            trustStore.load(null, null);
            trustStore.setCertificateEntry("couchdb-ca", certificate);
            TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(trustStore);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trustManagers.getTrustManagers(), null);
            return context;
        } catch (IOException | GeneralSecurityException | RuntimeException error) {
            throw new ConnectorException(
                ConnectorException.ErrorCategory.CONFIGURATION,
                "COUCHDB_TLS_CA", false,
                "CouchDB tlsCAFile could not be loaded");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "COUCHDB_CONFIG", false, detail);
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

    enum AttachmentPolicy {
        OMIT,
        METADATA_ONLY
    }

    enum RevisionPolicy {
        STRIP_REV,
        PRESERVE_REV
    }

    enum ConflictPolicy {
        FAIL_ON_CONFLICT,
        NEW_EDITS_FALSE
    }

    record Settings(
        URI baseUri, String database, String authHeader,
        boolean tlsEnabled, String tlsCAFile, int pageSize,
        AttachmentPolicy attachmentPolicy, RevisionPolicy revisionPolicy,
        ConflictPolicy conflictPolicy, Duration timeout
    ) {}
}
