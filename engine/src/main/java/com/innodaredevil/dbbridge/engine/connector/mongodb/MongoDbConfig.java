package com.innodaredevil.dbbridge.engine.connector.mongodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.mongodb.MongoCredential;
import com.mongodb.WriteConcern;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.MongoClientSettings;
import com.mongodb.ServerAddress;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

final class MongoDbConfig {
    private MongoDbConfig() {}

    static ConnectionSettings settings(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"mongodb".equals(config.connectorId())) {
            throw configuration("Config is not for the MongoDB provider");
        }
        Map<String, String> options = config.options();
        Set<String> allowed = Set.of(
            "host", "port", "database", "username", "authDatabase",
            "tls", "tlsMode", "tlsCAFile", "writeConcern",
            "fieldScanMode", "fieldScanLimit");
        if (options.keySet().stream().anyMatch(key -> !allowed.contains(key))) {
            throw configuration("MongoDB config contains an unsupported option");
        }
        String host = required(options, "host");
        if (!host.matches("[A-Za-z0-9._:\\[\\]-]{1,253}")) {
            throw configuration("MongoDB host contains invalid characters");
        }
        int port = integer(options, "port", 27017);
        if (port < 1 || port > 65535) {
            throw configuration("MongoDB port is outside the valid range");
        }
        String database = required(options, "database");
        if (!database.matches("[A-Za-z0-9_$-]{1,63}")) {
            throw configuration("MongoDB database name is invalid");
        }
        String authDatabase = options.getOrDefault("authDatabase", database).trim();
        if (!authDatabase.matches("[A-Za-z0-9_$-]{1,63}")) {
            throw configuration("MongoDB authentication database name is invalid");
        }
        long configuredTimeoutMillis;
        try {
            configuredTimeoutMillis = config.timeout().toMillis();
        } catch (ArithmeticException error) {
            throw configuration("MongoDB timeout is outside the supported range");
        }
        if (configuredTimeoutMillis > Integer.MAX_VALUE) {
            throw configuration("MongoDB timeout is outside the supported range");
        }
        int timeoutMillis = (int) Math.max(1, configuredTimeoutMillis);
        MongoClientSettings.Builder builder = MongoClientSettings.builder()
            .applyToClusterSettings(b -> b.hosts(java.util.List.of(
                new ServerAddress(host, port))))
            .applyToSocketSettings(b -> b.connectTimeout(
                (int) timeoutMillis, TimeUnit.MILLISECONDS)
                .readTimeout((int) timeoutMillis, TimeUnit.MILLISECONDS))
            .applyToServerSettings(b -> b.heartbeatFrequency(
                10_000, TimeUnit.MILLISECONDS))
            .applyToClusterSettings(b -> b.serverSelectionTimeout(
                timeoutMillis, TimeUnit.MILLISECONDS));
        String username = options.get("username");
        if (username != null && !username.isBlank()) {
            if (config.secret() == null) {
                throw configuration("MongoDB password secret reference is required");
            }
            String password = secretResolver.apply(config.secret().secretId());
            if (password == null || password.isBlank()) {
                throw configuration("The referenced MongoDB secret is unavailable");
            }
            builder.credential(MongoCredential.createCredential(
                username.trim(), authDatabase, password.toCharArray()));
        } else if (config.secret() != null) {
            throw configuration("MongoDB secret reference requires a username");
        }
        String legacyTls = options.get("tls");
        if (legacyTls != null
            && !Set.of("true", "false").contains(legacyTls.trim().toLowerCase(Locale.ROOT))) {
            throw configuration("MongoDB 'tls' must be true or false");
        }
        String tlsMode = options.getOrDefault("tlsMode",
            "true".equalsIgnoreCase(legacyTls) ? "REQUIRED" : "DISABLED")
            .trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DISABLED", "REQUIRED").contains(tlsMode)) {
            throw configuration("MongoDB TLS mode is unsupported");
        }
        String caFile = options.get("tlsCAFile");
        if (caFile != null && !caFile.isBlank() && !"REQUIRED".equals(tlsMode)) {
            throw configuration("MongoDB tlsCAFile requires TLS mode REQUIRED");
        }
        if ("REQUIRED".equals(tlsMode)) {
            SSLContext context = caFile == null || caFile.isBlank()
                ? null : sslContext(caFile);
            builder.applyToSslSettings(b -> {
                b.enabled(true).invalidHostNameAllowed(false);
                if (context != null) b.context(context);
            });
        }
        String concern = options.getOrDefault("writeConcern", "ACKNOWLEDGED")
            .trim().toUpperCase(Locale.ROOT);
        WriteConcern writeConcern = switch (concern) {
            case "ACKNOWLEDGED" -> WriteConcern.ACKNOWLEDGED;
            case "MAJORITY" -> WriteConcern.MAJORITY;
            default -> throw configuration("MongoDB writeConcern is unsupported");
        };
        int scanLimit = integer(options, "fieldScanLimit", 1000);
        if (scanLimit < 1 || scanLimit > 100000) {
            throw configuration("MongoDB fieldScanLimit is outside the valid range");
        }
        String scanMode = options.getOrDefault("fieldScanMode", "SAMPLE")
            .trim().toUpperCase(Locale.ROOT);
        if (!Set.of("SAMPLE", "FULL").contains(scanMode)) {
            throw configuration("MongoDB fieldScanMode is unsupported");
        }
        return new ConnectionSettings(MongoClients.create(builder.build()),
            database, authDatabase, writeConcern, config.timeout(), scanMode, scanLimit);
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("MongoDB '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw configuration("MongoDB '" + name + "' must be an integer");
        }
    }

    private static SSLContext sslContext(String caFile) {
        try (InputStream input = Files.newInputStream(Path.of(caFile))) {
            var certificate = java.security.cert.CertificateFactory.getInstance("X.509")
                .generateCertificate(input);
            KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
            trustStore.load(null, null);
            trustStore.setCertificateEntry("mongodb-ca", certificate);
            TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(trustStore);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trustManagers.getTrustManagers(), null);
            return context;
        } catch (IOException | GeneralSecurityException | RuntimeException error) {
            throw new ConnectorException(
                ConnectorException.ErrorCategory.CONFIGURATION,
                "MONGODB_TLS_CA", false,
                "MongoDB tlsCAFile could not be loaded");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "MONGODB_CONFIG", false, detail);
    }

    record ConnectionSettings(
        MongoClient client, String database, String authDatabase,
        WriteConcern writeConcern, Duration timeout, String scanMode, int scanLimit
    ) {}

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
}
