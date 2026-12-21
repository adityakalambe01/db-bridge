package com.innodaredevil.dbbridge.engine.connector.mariadb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.io.IOException;
import java.sql.SQLException;

final class MariaDbErrors {
    private MariaDbErrors() {}

    static ConnectorException sqlError(SQLException error) {
        String state = error.getSQLState();
        int vendorCode = error.getErrorCode();
        ConnectorException.ErrorCategory category;
        if (hasStreamLimitCause(error)) {
            category = ConnectorException.ErrorCategory.DATA;
        } else if (state != null && state.startsWith("28")) {
            category = ConnectorException.ErrorCategory.AUTHENTICATION;
        } else if (state != null && state.startsWith("42")
            && (vendorCode == 1044 || vendorCode == 1142 || vendorCode == 1227)) {
            category = ConnectorException.ErrorCategory.AUTHORIZATION;
        } else if (state != null && (state.startsWith("22") || state.startsWith("23"))) {
            category = ConnectorException.ErrorCategory.DATA;
        } else if (state != null && state.startsWith("42")) {
            category = ConnectorException.ErrorCategory.CONFIGURATION;
        } else {
            category = ConnectorException.ErrorCategory.CONNECTION;
        }
        boolean retryable = (state != null && state.startsWith("08"))
            || "40001".equals(state) || vendorCode == 1205 || vendorCode == 1213;
        return new ConnectorException(
            category, Integer.toString(vendorCode), retryable,
            "MariaDB operation failed", error);
    }

    private static boolean hasStreamLimitCause(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof IOException
                && "MariaDB stream exceeded its byte limit".equals(cause.getMessage())) {
                return true;
            }
        }
        return false;
    }
}
