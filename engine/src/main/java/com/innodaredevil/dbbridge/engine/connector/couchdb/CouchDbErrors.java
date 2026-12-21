package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.io.IOException;
import java.net.http.HttpTimeoutException;
import javax.net.ssl.SSLException;

final class CouchDbErrors {
    private CouchDbErrors() {}

    static ConnectorException fromStatus(int statusCode, String context) {
        return switch (statusCode) {
            case 401 -> new ConnectorException(
                ConnectorException.ErrorCategory.AUTHENTICATION,
                "COUCHDB_AUTH", false, "CouchDB authentication failed during " + context);
            case 403 -> new ConnectorException(
                ConnectorException.ErrorCategory.AUTHORIZATION,
                "COUCHDB_PERMISSION", false, "CouchDB denied permission during " + context);
            case 404 -> new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "COUCHDB_NOT_FOUND", false, "CouchDB resource not found during " + context);
            case 409 -> new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "COUCHDB_CONFLICT", false, "CouchDB document conflict during " + context);
            case 413 -> new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "COUCHDB_PAYLOAD_TOO_LARGE", false,
                "CouchDB rejected oversized payload during " + context);
            case 429 -> new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "COUCHDB_RATE_LIMITED", true, "CouchDB rate-limited request during " + context);
            default -> statusCode >= 500
                ? new ConnectorException(
                    ConnectorException.ErrorCategory.CONNECTION,
                    "COUCHDB_SERVER_ERROR", true,
                    "CouchDB server error (" + statusCode + ") during " + context)
                : new ConnectorException(
                    ConnectorException.ErrorCategory.DATA,
                    "COUCHDB_HTTP_ERROR", false,
                    "CouchDB request failed (" + statusCode + ") during " + context);
        };
    }

    static ConnectorException translate(Throwable error, String context) {
        if (error instanceof ConnectorException connectorError) {
            return connectorError;
        }
        if (error instanceof HttpTimeoutException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.TIMEOUT,
                "COUCHDB_TIMEOUT", true, "CouchDB request timed out during " + context, error);
        }
        if (error instanceof SSLException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "COUCHDB_TLS_ERROR", false, "CouchDB TLS verification failed during " + context, error);
        }
        if (error instanceof IOException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "COUCHDB_IO_ERROR", true, "CouchDB network error during " + context, error);
        }
        if (error instanceof InterruptedException) {
            Thread.currentThread().interrupt();
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "COUCHDB_INTERRUPTED", true, "CouchDB request interrupted during " + context, error);
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA,
            "COUCHDB_ERROR", false, "CouchDB operation failed during " + context, error);
    }

    static ConnectorException dataError(String code, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, detail);
    }
}
