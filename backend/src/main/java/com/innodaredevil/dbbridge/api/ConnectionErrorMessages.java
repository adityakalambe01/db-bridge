package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.ConnectionSecretRedactor;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;

final class ConnectionErrorMessages {
    private ConnectionErrorMessages() {
    }

    static String safeDetail(ConnectorException exception) {
        String detail = exception.getMessage();
        if (detail == null || detail.isBlank()) {
            return "The database connection operation failed";
        }
        return ConnectionSecretRedactor.redact(detail);
    }
}
