package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

final class SqlServerConfig {
    private static final Set<String> SUPPORTED_OPTIONS = Set.of(
        "host", "port", "database", "schema", "authMode", "username",
        "encrypt", "trustServerCertificate", "applicationName");
    private static final Set<String> AUTH_MODES = Set.of("SQL_PASSWORD", "INTEGRATED");
    private static final Set<String> ENCRYPT_MODES = Set.of("true", "false", "strict");

    private SqlServerConfig() {}

    static ConnectionSettings settings(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        if (config == null || !"sqlserver".equals(config.connectorId())) {
            throw configuration("Config is not for the SQL Server provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key -> !SUPPORTED_OPTIONS.contains(key))) {
            throw configuration("SQL Server config contains an unsupported option");
        }
        String host = required(options, "host");
        String database = required(options, "database");
        if (!host.matches("[A-Za-z0-9._:\\[\\]-]{1,253}")) {
            throw configuration("SQL Server host contains invalid characters");
        }
        if (!database.matches("[A-Za-z0-9_$-]{1,128}")) {
            throw configuration("SQL Server database name contains invalid characters");
        }
        String schema = options.getOrDefault("schema", "dbo").trim();
        if (schema.isEmpty() || schema.length() > 128) {
            throw configuration("SQL Server 'schema' must be between 1 and 128 characters");
        }
        int port = integer(options, "port", 1433);
        if (port < 1 || port > 65535) {
            throw configuration("SQL Server port is outside the valid range");
        }
        String authMode = options.getOrDefault("authMode", "SQL_PASSWORD")
            .trim().toUpperCase(Locale.ROOT);
        if (!AUTH_MODES.contains(authMode)) {
            throw configuration("SQL Server 'authMode' is not supported");
        }
        String encrypt = options.getOrDefault("encrypt", "true")
            .trim().toLowerCase(Locale.ROOT);
        if (!ENCRYPT_MODES.contains(encrypt)) {
            throw configuration("SQL Server 'encrypt' must be true, false, or strict");
        }
        boolean trustServerCertificate = parseBoolean(
            options.get("trustServerCertificate"), false, "trustServerCertificate");
        if ("strict".equals(encrypt) && trustServerCertificate) {
            throw configuration(
                "SQL Server 'trustServerCertificate' cannot be true when 'encrypt' is strict");
        }
        Properties properties = buildProperties(
            config, options, secretResolver, database, authMode, encrypt, trustServerCertificate);
        String jdbcHost = host.contains(":") && !host.startsWith("[")
            ? "[" + host + "]" : host;
        String url = "jdbc:sqlserver://" + jdbcHost + ":" + port;
        return new ConnectionSettings(url, properties, database, schema, config.timeout());
    }

    private static Properties buildProperties(
        ConnectorConfig config,
        Map<String, String> options,
        Function<String, String> secretResolver,
        String database,
        String authMode,
        String encrypt,
        boolean trustServerCertificate
    ) {
        Properties properties = new Properties();
        properties.setProperty("databaseName", database);
        properties.setProperty("encrypt", encrypt);
        properties.setProperty("trustServerCertificate",
            Boolean.toString(trustServerCertificate));
        int loginTimeoutSeconds = (int) Math.max(1, config.timeout().toSeconds());
        properties.setProperty("loginTimeout", Integer.toString(loginTimeoutSeconds));
        properties.setProperty("socketTimeout",
            Long.toString(Math.max(1, config.timeout().toMillis())));
        properties.setProperty("selectMethod", "cursor");
        properties.setProperty("sendStringParametersAsUnicode", "true");
        String appName = options.get("applicationName");
        if (appName != null && !appName.isBlank()) {
            properties.setProperty("applicationName", appName.trim());
        }
        if ("INTEGRATED".equals(authMode)) {
            if (options.containsKey("username") || config.secret() != null) {
                throw configuration(
                    "SQL Server 'username' and secret reference are not allowed with INTEGRATED auth");
            }
            properties.setProperty("integratedSecurity", "true");
        } else {
            String username = required(options, "username");
            if (config.secret() == null) {
                throw configuration("SQL Server password secret reference is required");
            }
            String password = secretResolver.apply(config.secret().secretId());
            if (password == null || password.isBlank()) {
                throw configuration("The referenced SQL Server secret is unavailable");
            }
            properties.setProperty("user", username);
            properties.setProperty("password", password);
        }
        return properties;
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("SQL Server '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("SQL Server '" + name + "' must be an integer");
        }
    }

    private static boolean parseBoolean(String value, boolean fallback, String name) {
        if (value == null || value.isBlank()) return fallback;
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(normalized)) return true;
        if ("false".equals(normalized)) return false;
        throw configuration("SQL Server '" + name + "' must be true or false");
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "SQLSERVER_CONFIG",
            false,
            detail);
    }

    record ConnectionSettings(
        String url, Properties properties, String database, String schema, Duration timeout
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
