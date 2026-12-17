package com.innodaredevil.dbbridge.engine.connector.postgresql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

final class PostgreSqlConfig {
    private PostgreSqlConfig() {
    }

    static ConnectionSettings settings(
        ConnectorConfig config,
        Function<String, String> secretResolver
    ) {
        if (config == null) {
            throw configuration("Connector config is required");
        }
        if (!"postgresql".equals(config.connectorId())) {
            throw configuration("Config is not for the PostgreSQL provider");
        }
        Map<String, String> options = config.options();
        String host = required(options, "host");
        String database = required(options, "database");
        String username = required(options, "username");
        if (host.contains("/") || host.contains("?") || host.contains("#")
            || host.chars().anyMatch(Character::isWhitespace)) {
            throw configuration("PostgreSQL host contains invalid characters");
        }
        if (database.contains("/") || database.contains("?") || database.contains("#")
            || database.chars().anyMatch(Character::isWhitespace)) {
            throw configuration("PostgreSQL database contains invalid characters");
        }
        int port = integer(options, "port", 5432);
        if (port < 1 || port > 65535) {
            throw configuration("PostgreSQL port is outside the valid range");
        }
        String secretId = config.secret() == null ? null : config.secret().secretId();
        if (secretId == null) {
            throw configuration("PostgreSQL password secret reference is required");
        }
        String password = secretResolver.apply(secretId);
        if (password == null || password.isBlank()) {
            throw configuration("The referenced PostgreSQL secret is unavailable");
        }
        boolean ssl = booleanOption(options, "ssl", false);
        String sslMode = options.getOrDefault("sslmode", "prefer")
            .trim().toLowerCase(Locale.ROOT);
        if (!Set.of("disable", "allow", "prefer", "require", "verify-ca", "verify-full")
            .contains(sslMode)) {
            throw configuration("PostgreSQL 'sslmode' is not supported");
        }
        Properties properties = new Properties();
        properties.setProperty("user", username);
        properties.setProperty("password", password);
        properties.setProperty("ssl", Boolean.toString(ssl));
        properties.setProperty("sslmode", sslMode);
        properties.setProperty("connectTimeout",
            Long.toString(Math.max(1, config.timeout().toMillis() / 1000)));
        properties.setProperty("socketTimeout",
            Long.toString(Math.max(1, config.timeout().toSeconds())));
        String jdbcHost = host.contains(":") && !host.startsWith("[")
            ? "[" + host + "]"
            : host;
        String url = "jdbc:postgresql://" + jdbcHost + ":" + port + "/" + database;
        return new ConnectionSettings(url, properties, username, config.timeout());
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("PostgreSQL '" + name + "' is required");
        }
        return value.trim();
    }

    static int integer(Map<String, String> options, String name, int defaultValue) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw configuration("PostgreSQL '" + name + "' must be an integer");
        }
    }

    private static boolean booleanOption(
        Map<String, String> options,
        String name,
        boolean defaultValue
    ) {
        String value = options.get(name);
        if (value == null) {
            return defaultValue;
        }
        if (value.isBlank()) {
            throw configuration("PostgreSQL '" + name + "' must be true or false");
        }
        if ("true".equalsIgnoreCase(value.trim())) {
            return true;
        }
        if ("false".equalsIgnoreCase(value.trim())) {
            return false;
        }
        throw configuration("PostgreSQL '" + name + "' must be true or false");
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "POSTGRES_CONFIG",
            false,
            detail);
    }

    record ConnectionSettings(
        String url,
        Properties properties,
        String username,
        Duration timeout
    ) {
    }

    static Function<String, String> environmentSecretResolver() {
        return secretId -> {
            String exact = System.getenv(secretId);
            if (exact != null) {
                return exact;
            }
            String normalized = secretId.toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "_");
            String prefixed = System.getenv("DBBRIDGE_SECRET_" + normalized);
            if (prefixed != null) {
                return prefixed;
            }
            return System.getProperty("dbbridge.secret." + secretId);
        };
    }
}
