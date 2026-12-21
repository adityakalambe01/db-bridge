package com.innodaredevil.dbbridge.engine.connector.h2;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

final class H2Config {
    private static final Set<String> ALLOWED_OPTIONS = Set.of(
        "mode", "path", "readOnly", "allowedRoot", "dbCloseDelaySeconds", "username");

    private H2Config() {}

    static ConnectionSettings settings(ConnectorConfig config) {
        if (config == null) throw configuration("Connector config is required");
        if (!"h2".equals(config.connectorId())) {
            throw configuration("Config is not for the H2 provider");
        }
        if (!ALLOWED_OPTIONS.containsAll(config.options().keySet())) {
            throw configuration("H2 config contains an unsupported option");
        }
        String mode = config.options().getOrDefault("mode", "mem").trim().toLowerCase();
        if (!"mem".equals(mode) && !"file".equals(mode)) {
            throw configuration("H2 'mode' must be 'mem' or 'file'");
        }
        String path = required(config.options(), "path");
        if (path.indexOf('\0') >= 0 || path.contains(";") || path.contains("://")) {
            throw configuration("H2 path must not contain URL parameters or schemes");
        }
        boolean readOnly = booleanOption(config.options(), "readOnly", false);
        int closeDelay = integerOption(config.options(), "dbCloseDelaySeconds", -1);
        if (closeDelay < -1 || closeDelay > 3600) {
            throw configuration("H2 dbCloseDelaySeconds must be between -1 and 3600");
        }
        String url;
        if ("mem".equals(mode)) {
            if (!path.matches("[A-Za-z0-9_-]{1,64}")) {
                throw configuration("H2 in-memory name must match [A-Za-z0-9_-]{1,64}");
            }
            url = "jdbc:h2:mem:" + path + ";DB_CLOSE_DELAY=" + closeDelay;
        } else {
            Path resolved = validateFilePath(path, config.options().get("allowedRoot"));
            url = "jdbc:h2:file:" + resolved + (readOnly ? ";ACCESS_MODE_DATA=r" : "");
        }
        String username = config.options().getOrDefault("username", "sa");
        String password = com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlSupport
            .resolvePassword(config);
        return new ConnectionSettings(
            url, mode, readOnly, username, password, config.timeout());
    }

    private static Path validateFilePath(String path, String allowedRoot) {
        Path target;
        try {
            target = Path.of(path).toAbsolutePath().normalize();
        } catch (InvalidPathException error) {
            throw configuration("H2 file path is invalid");
        }
        if (allowedRoot != null && !allowedRoot.isBlank()) {
            Path root;
            try {
                root = Path.of(allowedRoot).toAbsolutePath().normalize();
            } catch (InvalidPathException error) {
                throw configuration("H2 allowedRoot is invalid");
            }
            if (!target.startsWith(root)) {
                throw configuration("H2 file path is outside the allowed root policy");
            }
        }
        return target;
    }

    static Connection open(ConnectionSettings settings) throws SQLException {
        String user = settings.username() == null || settings.username().isBlank()
            ? "sa" : settings.username();
        String pass = settings.password() == null ? "" : settings.password();
        Connection connection = DriverManager.getConnection(settings.url(), user, pass);
        try {
            connection.setAutoCommit(false);
            return connection;
        } catch (SQLException error) {
            connection.close();
            throw error;
        }
    }

    private static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("H2 '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integerOption(Map<String, String> options, String name, int defaultValue) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return defaultValue;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("H2 '" + name + "' must be an integer");
        }
    }

    private static boolean booleanOption(
        Map<String, String> options, String name, boolean defaultValue
    ) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return defaultValue;
        if ("true".equalsIgnoreCase(value.trim())) return true;
        if ("false".equalsIgnoreCase(value.trim())) return false;
        throw configuration("H2 '" + name + "' must be true or false");
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION, "H2_CONFIG", false, detail);
    }

    record ConnectionSettings(
        String url, String mode, boolean readOnly,
        String username, String password, Duration timeout
    ) {}
}
