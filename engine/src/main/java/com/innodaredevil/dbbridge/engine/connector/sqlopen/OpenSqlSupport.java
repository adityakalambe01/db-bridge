package com.innodaredevil.dbbridge.engine.connector.sqlopen;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.SQLException;
import java.util.Map;

/**
 * Shared validation, quoting, and safe retry classification helpers for Phase 07
 * open and distributed SQL providers. Providers always keep independent IDs,
 * configs, and capability profiles.
 */
public final class OpenSqlSupport {
    private OpenSqlSupport() {}

    public static String requireConnectorId(ConnectorConfig config, String expectedId) {
        if (config == null) {
            throw configError(expectedId, "Connector config is required");
        }
        if (!expectedId.equals(config.connectorId())) {
            throw configError(expectedId, "Config is not for provider '" + expectedId + "'");
        }
        return expectedId;
    }

    public static String requiredOption(
        Map<String, String> options, String providerId, String name
    ) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configError(providerId, providerId + " '" + name + "' is required");
        }
        return value.trim();
    }

    public static String requireSafeUrlToken(
        Map<String, String> options, String providerId, String name
    ) {
        String value = requiredOption(options, providerId, name);
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == ';' || ch == '?' || ch == '&' || ch == '(' || ch == ')'
                || ch == '\0' || ch == '\r' || ch == '\n' || Character.isWhitespace(ch)) {
                throw configError(providerId,
                    providerId + " '" + name + "' contains disallowed URL characters");
            }
        }
        return value;
    }

    public static String resolvePassword(ConnectorConfig config) {
        if (config == null || config.secret() == null) {
            return "";
        }
        throw configError(config.connectorId(),
            "SecretReference '" + config.secret().secretId()
                + "' requires a SecretResolver; raw reference IDs are never used as passwords");
    }

    public static int parsePort(
        Map<String, String> options, String providerId, int defaultPort
    ) {
        String raw = options.get("port");
        if (raw == null || raw.isBlank()) {
            return defaultPort;
        }
        try {
            int port = Integer.parseInt(raw.trim());
            if (port < 1 || port > 65535) {
                throw configError(providerId, "Port must be between 1 and 65535");
            }
            return port;
        } catch (NumberFormatException error) {
            throw configError(providerId, "Port must be an integer");
        }
    }

    public static String quoteDouble(String providerId, String identifier) {
        if (identifier == null || identifier.isBlank() || identifier.indexOf('\0') >= 0) {
            throw configError(providerId, "Invalid identifier");
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    public static String quoteBacktick(String providerId, String identifier) {
        if (identifier == null || identifier.isBlank() || identifier.indexOf('\0') >= 0) {
            throw configError(providerId, "Invalid identifier");
        }
        return "`" + identifier.replace("`", "``") + "`";
    }

    public static boolean isSerializationRetry(SQLException error) {
        if (error == null) return false;
        String state = error.getSQLState();
        int code = error.getErrorCode();
        return "40001".equals(state)
            || "40P01".equals(state)
            || code == 1213
            || code == 8028
            || code == 9007;
    }

    public static ConnectorException classifySqlError(
        String providerId, String codePrefix, SQLException error
    ) {
        String state = error.getSQLState();
        if (isSerializationRetry(error)) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                codePrefix + "_RETRY_SERIALIZATION",
                true,
                providerId + " serialization/contention conflict; retry transaction safely");
        }
        if ("28000".equals(state) || "28P01".equals(state)) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHENTICATION,
                codePrefix + "_AUTH",
                false,
                providerId + " authentication failed");
        }
        if (state != null && state.startsWith("08")) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                codePrefix + "_CONNECTION",
                true,
                providerId + " connection failed");
        }
        if (state != null && state.startsWith("23")) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                codePrefix + "_CONSTRAINT",
                false,
                providerId + " constraint violation");
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA,
            codePrefix + "_SQL_ERROR",
            false,
            providerId + " SQL error (SQLState " + (state == null ? "unknown" : state) + ")");
    }

    public static ConnectorException configError(String providerId, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            providerId.toUpperCase() + "_CONFIG",
            false,
            detail);
    }

    public static ConnectorException driverMissingError(String providerId, String driverClass) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            providerId.toUpperCase() + "_DRIVER_MISSING",
            false,
            providerId + " JDBC driver is not on the classpath: " + driverClass);
    }
}
