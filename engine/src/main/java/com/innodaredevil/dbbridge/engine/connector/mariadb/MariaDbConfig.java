package com.innodaredevil.dbbridge.engine.connector.mariadb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

final class MariaDbConfig {
    private static final Set<String> SUPPORTED_OPTIONS = Set.of(
        "host", "port", "database", "username", "sslMode", "serverSslCert", "sqlMode");
    private static final Set<String> SSL_MODES =
        Set.of("disable", "trust", "verify-ca", "verify-full");

    private MariaDbConfig() {}

    static ConnectionSettings settings(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"mariadb".equals(config.connectorId())) {
            throw configuration("Config is not for the MariaDB provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key -> !SUPPORTED_OPTIONS.contains(key))) {
            throw configuration("MariaDB config contains an unsupported option");
        }
        String host = required(options, "host");
        String database = required(options, "database");
        String username = required(options, "username");
        if (!host.matches("[A-Za-z0-9._:\\[\\]-]{1,253}")) {
            throw configuration("MariaDB host contains invalid characters");
        }
        if (!database.matches("[A-Za-z0-9_$-]{1,64}")) {
            throw configuration("MariaDB database name contains invalid characters");
        }
        int port = integer(options, "port", 3306);
        if (port < 1 || port > 65535) {
            throw configuration("MariaDB port is outside the valid range");
        }
        if (config.secret() == null) {
            throw configuration("MariaDB password secret reference is required");
        }
        String password = secretResolver.apply(config.secret().secretId());
        if (password == null || password.isBlank()) {
            throw configuration("The referenced MariaDB secret is unavailable");
        }
        String sslMode = options.getOrDefault("sslMode", "verify-full")
            .trim().toLowerCase(Locale.ROOT);
        if (!SSL_MODES.contains(sslMode)) {
            throw configuration("MariaDB 'sslMode' is not supported");
        }
        String sqlMode = options.get("sqlMode");
        if (sqlMode != null && !sqlMode.isBlank()
            && !sqlMode.trim().matches("[A-Za-z][A-Za-z0-9_]*(,[A-Za-z][A-Za-z0-9_]*)*")) {
            throw configuration("MariaDB 'sqlMode' must be a comma-separated list of SQL modes");
        }
        String serverSslCert = options.get("serverSslCert");
        if (serverSslCert != null && !serverSslCert.isBlank()
            && !"verify-ca".equals(sslMode) && !"verify-full".equals(sslMode)) {
            throw configuration(
                "MariaDB 'serverSslCert' requires 'sslMode' of verify-ca or verify-full");
        }
        Properties properties = buildProperties(
            username, password, sslMode, serverSslCert,
            sqlMode, config.timeout());
        String jdbcHost = host.contains(":") && !host.startsWith("[")
            ? "[" + host + "]" : host;
        String url = "jdbc:mariadb://" + jdbcHost + ":" + port + "/" + database;
        return new ConnectionSettings(url, properties, database, config.timeout());
    }

    private static Properties buildProperties(
        String username, String password, String sslMode,
        String serverSslCert, String sqlMode, Duration timeout
    ) {
        Properties properties = new Properties();
        properties.setProperty("user", username);
        properties.setProperty("password", password);
        properties.setProperty("sslMode", sslMode);
        if (serverSslCert != null && !serverSslCert.isBlank()) {
            properties.setProperty("serverSslCert", serverSslCert.trim());
        }
        if (sqlMode != null && !sqlMode.isBlank()) {
            properties.setProperty("sessionVariables", "sql_mode='" + sqlMode.trim() + "'");
        }
        properties.setProperty("useServerPrepStmts", "true");
        properties.setProperty("connectTimeout",
            Long.toString(Math.max(1, timeout.toMillis())));
        properties.setProperty("socketTimeout",
            Long.toString(Math.max(1, timeout.toMillis())));
        return properties;
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("MariaDB '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("MariaDB '" + name + "' must be an integer");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "MARIADB_CONFIG",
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
