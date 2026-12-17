package com.innodaredevil.dbbridge.engine.connector.mysql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

final class MySqlConfig {
    private static final Set<String> SSL_MODES =
        Set.of("DISABLED", "PREFERRED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY");

    private MySqlConfig() {}

    static ConnectionSettings settings(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"mysql".equals(config.connectorId())) {
            throw configuration("Config is not for the MySQL provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key ->
            !Set.of("host", "port", "database", "username", "sslMode").contains(key))) {
            throw configuration("MySQL config contains an unsupported option");
        }
        String host = required(options, "host");
        String database = required(options, "database");
        String username = required(options, "username");
        if (!host.matches("[A-Za-z0-9._:\\[\\]-]{1,253}")) {
            throw configuration("MySQL host contains invalid characters");
        }
        if (!database.matches("[A-Za-z0-9_$-]{1,64}")) {
            throw configuration("MySQL database name contains invalid characters");
        }
        int port = integer(options, "port", 3306);
        if (port < 1 || port > 65535) {
            throw configuration("MySQL port is outside the valid range");
        }
        if (config.secret() == null) {
            throw configuration("MySQL password secret reference is required");
        }
        String password = secretResolver.apply(config.secret().secretId());
        if (password == null || password.isBlank()) {
            throw configuration("The referenced MySQL secret is unavailable");
        }
        String sslMode = options.getOrDefault("sslMode", "PREFERRED")
            .trim().toUpperCase(Locale.ROOT);
        if (!SSL_MODES.contains(sslMode)) {
            throw configuration("MySQL 'sslMode' is not supported");
        }
        Properties properties = new Properties();
        properties.setProperty("user", username);
        properties.setProperty("password", password);
        properties.setProperty("sslMode", sslMode);
        properties.setProperty("useCursorFetch", "true");
        properties.setProperty("useServerPrepStmts", "true");
        properties.setProperty("connectTimeout",
            Long.toString(Math.max(1, config.timeout().toMillis())));
        properties.setProperty("socketTimeout",
            Long.toString(Math.max(1, config.timeout().toMillis())));
        String jdbcHost = host.contains(":") && !host.startsWith("[")
            ? "[" + host + "]"
            : host;
        String url = "jdbc:mysql://" + jdbcHost + ":" + port + "/" + database;
        return new ConnectionSettings(url, properties, database, config.timeout());
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("MySQL '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw configuration("MySQL '" + name + "' must be an integer");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "MYSQL_CONFIG",
            false,
            detail);
    }

    record ConnectionSettings(
        String url, Properties properties, String database, Duration timeout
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
