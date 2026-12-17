package com.innodaredevil.dbbridge.engine.connector;

public final class ConnectorException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final ErrorCategory category;
    private final String vendorCode;
    private final boolean retryable;

    public ConnectorException(
        ErrorCategory category,
        String vendorCode,
        boolean retryable,
        String detail
    ) {
        this(category, vendorCode, retryable, detail, null);
    }

    public ConnectorException(
        ErrorCategory category,
        String vendorCode,
        boolean retryable,
        String detail,
        Throwable cause
    ) {
        super(Redactor.redact(detail),
            cause == null ? null : new RedactedCause(cause));
        this.category = category == null ? ErrorCategory.UNKNOWN : category;
        this.vendorCode = vendorCode == null || vendorCode.isBlank()
            ? null
            : vendorCode.trim();
        this.retryable = retryable;
    }

    public ErrorCategory category() {
        return category;
    }

    public String vendorCode() {
        return vendorCode;
    }

    public boolean retryable() {
        return retryable;
    }

    public ConnectorException(
        ErrorCategory category,
        String detail,
        Throwable cause
    ) {
        this(category, null, false, detail, cause);
    }

    public enum ErrorCategory {
        AUTHENTICATION,
        AUTHORIZATION,
        CONFIGURATION,
        CONNECTION,
        TIMEOUT,
        UNSUPPORTED_OPERATION,
        DATA,
        UNKNOWN
    }

    private static final class Redactor {
        private Redactor() {
        }

        private static String redact(String detail) {
            if (detail == null || detail.isBlank()) {
                return "Database connector operation failed";
            }
            return detail
                .replaceAll("(?i)[\"']?(password|passwd|secret|token|authorization)[\"']?"
                    + "\\s*[=:]\\s*[\"']?[^\\s,;}&\"']+", "<redacted>")
                .replaceAll("(?i)[\"']?(api_key|access_key|private_key|auth_token)[\"']?"
                    + "\\s*[=:]\\s*[\"']?[^\\s,;}&\"']+", "<redacted>")
                .replaceAll("(?i)([a-z][a-z0-9+.-]*:[a-z][a-z0-9+.-]*://)[^/@\\s]+@", "$1<redacted>@")
                .replaceAll("(?i)([a-z][a-z0-9+.-]*://)[^/@\\s]+@", "$1<redacted>@");
        }
    }

    private static final class RedactedCause extends Throwable {
        private static final long serialVersionUID = 1L;

        private RedactedCause(Throwable cause) {
            super(Redactor.redact(
                cause == null ? null : cause.getMessage()),
                null);
        }
    }
}
