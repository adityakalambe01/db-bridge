package com.innodaredevil.dbbridge.engine.connector.redis;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.RedisCommandTimeoutException;
import io.lettuce.core.RedisConnectionException;
import java.util.Locale;

final class RedisErrors {
    private RedisErrors() {}

    static ConnectorException translate(Throwable error) {
        if (error instanceof ConnectorException connectorError) {
            return connectorError;
        }
        String message = error.getMessage() == null ? "" : error.getMessage();
        String upper = message.toUpperCase(Locale.ROOT);
        if (error instanceof RedisCommandTimeoutException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.TIMEOUT,
                "REDIS_TIMEOUT", true, "Redis command timed out", error);
        }
        if (error instanceof RedisCommandExecutionException) {
            if (upper.contains("WRONGPASS") || upper.contains("NOAUTH")
                || upper.contains("INVALID PASSWORD")) {
                return new ConnectorException(
                    ConnectorException.ErrorCategory.AUTHENTICATION,
                    "REDIS_AUTH", false, "Redis authentication failed", error);
            }
            if (upper.contains("NOPERM")) {
                return new ConnectorException(
                    ConnectorException.ErrorCategory.AUTHORIZATION,
                    "REDIS_PERMISSION", false,
                    "Redis user lacks required permission", error);
            }
            if (upper.contains("WRONGTYPE")) {
                return new ConnectorException(
                    ConnectorException.ErrorCategory.DATA,
                    "REDIS_WRONG_TYPE", false,
                    "Redis key type mismatch during operation", error);
            }
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "REDIS_COMMAND_ERROR", false,
                "Redis command execution failed", error);
        }
        if (error instanceof RedisConnectionException) {
            if (upper.contains("WRONGPASS") || upper.contains("NOAUTH")
                || upper.contains("ERR AUTH")) {
                return new ConnectorException(
                    ConnectorException.ErrorCategory.AUTHENTICATION,
                    "REDIS_AUTH", false, "Redis authentication failed", error);
            }
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "REDIS_CONNECTION", true,
                "Unable to connect to Redis server", error);
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONNECTION,
            "REDIS_OPERATION_FAILED", true,
            "Redis operation failed", error);
    }

    static ConnectorException dataError(String code, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, detail);
    }

    static ConnectorException unsupported(String code, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.UNSUPPORTED_OPERATION, code, false, detail);
    }
}
