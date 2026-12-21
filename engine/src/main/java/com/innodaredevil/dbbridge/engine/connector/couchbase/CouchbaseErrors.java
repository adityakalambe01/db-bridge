package com.innodaredevil.dbbridge.engine.connector.couchbase;

import com.couchbase.client.core.error.AmbiguousTimeoutException;
import com.couchbase.client.core.error.AuthenticationFailureException;
import com.couchbase.client.core.error.BucketNotFoundException;
import com.couchbase.client.core.error.CasMismatchException;
import com.couchbase.client.core.error.CollectionNotFoundException;
import com.couchbase.client.core.error.DocumentExistsException;
import com.couchbase.client.core.error.DocumentNotFoundException;
import com.couchbase.client.core.error.UnambiguousTimeoutException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;

final class CouchbaseErrors {
    private CouchbaseErrors() {}

    static ConnectorException translate(Throwable error, String context) {
        if (error instanceof ConnectorException connectorError) {
            return connectorError;
        }
        if (error instanceof AuthenticationFailureException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHENTICATION,
                "COUCHBASE_AUTH", false,
                "Couchbase authentication failed during " + context, error);
        }
        if (error instanceof UnambiguousTimeoutException
            || error instanceof AmbiguousTimeoutException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.TIMEOUT,
                "COUCHBASE_TIMEOUT", true,
                "Couchbase request timed out during " + context, error);
        }
        if (error instanceof DocumentExistsException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "COUCHBASE_DOCUMENT_EXISTS", false,
                "Couchbase document already exists during " + context, error);
        }
        if (error instanceof CasMismatchException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "COUCHBASE_CAS_MISMATCH", false,
                "Couchbase CAS conflict during " + context, error);
        }
        if (error instanceof DocumentNotFoundException
            || error instanceof CollectionNotFoundException
            || error instanceof BucketNotFoundException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "COUCHBASE_NOT_FOUND", false,
                "Couchbase resource not found during " + context, error);
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONNECTION,
            "COUCHBASE_ERROR", true,
            "Couchbase operation failed during " + context, error);
    }

    static ConnectorException dataError(String code, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, detail);
    }
}
