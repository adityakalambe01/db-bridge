package com.innodaredevil.dbbridge.engine.connector.cassandra;

import com.datastax.oss.driver.api.core.AllNodesFailedException;
import com.datastax.oss.driver.api.core.DriverTimeoutException;
import com.datastax.oss.driver.api.core.auth.AuthenticationException;
import com.datastax.oss.driver.api.core.servererrors.InvalidQueryException;
import com.datastax.oss.driver.api.core.servererrors.QueryExecutionException;
import com.datastax.oss.driver.api.core.servererrors.UnauthorizedException;
import com.datastax.oss.driver.api.core.servererrors.UnavailableException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;

final class CassandraErrors {
    private CassandraErrors() {}

    static ConnectorException translate(Throwable error, String context) {
        if (error instanceof ConnectorException connectorError) {
            return connectorError;
        }
        if (error instanceof AuthenticationException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHENTICATION,
                "CASSANDRA_AUTH", false,
                "Cassandra authentication failed during " + context, error);
        }
        if (error instanceof UnauthorizedException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHORIZATION,
                "CASSANDRA_PERMISSION", false,
                "Cassandra denied permission during " + context, error);
        }
        if (error instanceof DriverTimeoutException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.TIMEOUT,
                "CASSANDRA_TIMEOUT", true,
                "Cassandra request timed out during " + context, error);
        }
        if (error instanceof UnavailableException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "CASSANDRA_CONSISTENCY_UNAVAILABLE", true,
                "Cassandra could not satisfy requested consistency during " + context, error);
        }
        if (error instanceof QueryExecutionException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "CASSANDRA_QUERY_EXECUTION", true,
                "Cassandra query execution failed during " + context, error);
        }
        if (error instanceof InvalidQueryException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "CASSANDRA_INVALID_QUERY", false,
                "Cassandra rejected query during " + context, error);
        }
        if (error instanceof AllNodesFailedException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "CASSANDRA_UNREACHABLE", true,
                "Unable to connect to any Cassandra contact point during " + context, error);
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONNECTION,
            "CASSANDRA_ERROR", true,
            "Cassandra operation failed during " + context, error);
    }

    static ConnectorException dataError(String code, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, detail);
    }
}
