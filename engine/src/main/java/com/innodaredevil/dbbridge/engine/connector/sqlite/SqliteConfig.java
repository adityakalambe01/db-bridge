package com.innodaredevil.dbbridge.engine.connector.sqlite;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

final class SqliteConfig {
    private SqliteConfig() {}

    static ConnectionSettings settings(ConnectorConfig config) {
        if (config == null) throw configuration("Connector config is required");
        if (!"sqlite".equals(config.connectorId())) {
            throw configuration("Config is not for the SQLite provider");
        }
        if (!Set.of("path", "readOnly", "foreignKeys", "busyTimeoutMs")
            .containsAll(config.options().keySet())) {
            throw configuration("SQLite config contains an unsupported option");
        }
        String path = required(config.options(), "path");
        if (path.indexOf('\0') >= 0 || path.startsWith("file:")
            || path.contains("://")) {
            throw configuration("SQLite path must be a plain filesystem path or :memory:");
        }
        boolean readOnly = booleanOption(config.options(), "readOnly", false);
        boolean foreignKeys = booleanOption(config.options(), "foreignKeys", true);
        int busyTimeout = integer(config.options(), "busyTimeoutMs", 5000);
        if (busyTimeout < 0 || busyTimeout > 300000) {
            throw configuration("SQLite busy timeout is outside the valid range");
        }
        if (!":memory:".equals(path)) {
            try {
                Path.of(path);
            } catch (InvalidPathException error) {
                throw configuration("SQLite path is invalid");
            }
            if (readOnly && !java.nio.file.Files.isRegularFile(Path.of(path))) {
                throw configuration("SQLite read-only file does not exist");
            }
        }
        String url = "jdbc:sqlite:" + path;
        if (readOnly) url += "?mode=ro";
        return new ConnectionSettings(url, readOnly, foreignKeys, busyTimeout, config.timeout());
    }

    static Connection open(ConnectionSettings settings) throws SQLException {
        Connection connection = DriverManager.getConnection(settings.url());
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout=" + settings.busyTimeoutMs());
                statement.execute("PRAGMA foreign_keys="
                    + (settings.foreignKeys() ? "ON" : "OFF"));
            }
            connection.setAutoCommit(false);
            return connection;
        } catch (SQLException error) {
            connection.close();
            throw error;
        }
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("SQLite '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int defaultValue) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw configuration("SQLite '" + name + "' must be an integer");
        }
    }

    private static boolean booleanOption(
        Map<String, String> options, String name, boolean defaultValue
    ) {
        String value = options.get(name);
        if (value == null) return defaultValue;
        if ("true".equalsIgnoreCase(value.trim())) return true;
        if ("false".equalsIgnoreCase(value.trim())) return false;
        throw configuration("SQLite '" + name + "' must be true or false");
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "SQLITE_CONFIG",
            false,
            detail);
    }

    record ConnectionSettings(
        String url, boolean readOnly, boolean foreignKeys, int busyTimeoutMs, Duration timeout
    ) {}
}
