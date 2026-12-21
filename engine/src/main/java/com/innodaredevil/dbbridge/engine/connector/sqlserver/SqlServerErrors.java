package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.io.IOException;
import java.sql.SQLException;

final class SqlServerErrors {
    private SqlServerErrors() {}

    static ConnectorException sqlError(SQLException error) {
        String state = error.getSQLState();
        int vendorCode = error.getErrorCode();
        ConnectorException.ErrorCategory category;
        if (hasStreamLimitCause(error)) {
            category = ConnectorException.ErrorCategory.DATA;
        } else if (vendorCode == 18456 || vendorCode == 18452
            || (state != null && state.startsWith("28"))) {
            category = ConnectorException.ErrorCategory.AUTHENTICATION;
        } else if (vendorCode == 229 || vendorCode == 230 || vendorCode == 262
            || vendorCode == 916 || vendorCode == 4060) {
            category = ConnectorException.ErrorCategory.AUTHORIZATION;
        } else if (state != null && (state.startsWith("22") || state.startsWith("23"))
            || vendorCode == 2627 || vendorCode == 2601 || vendorCode == 515) {
            category = ConnectorException.ErrorCategory.DATA;
        } else if (state != null && state.startsWith("42")) {
            category = ConnectorException.ErrorCategory.CONFIGURATION;
        } else {
            category = ConnectorException.ErrorCategory.CONNECTION;
        }
        boolean retryable = (state != null && state.startsWith("08"))
            || "40001".equals(state) || vendorCode == 1205 || vendorCode == -2;
        return new ConnectorException(
            category, Integer.toString(vendorCode), retryable,
            "SQL Server operation failed", error);
    }

    private static boolean hasStreamLimitCause(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof IOException
                && "SQL Server stream exceeded its byte limit".equals(cause.getMessage())) {
                return true;
            }
        }
        return false;
    }
}
