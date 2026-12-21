package com.innodaredevil.dbbridge.cli;

import java.util.regex.Pattern;

/**
 * Redacts credentials, tokens, authorization headers, and URI userinfo
 * from CLI stdout, stderr, debug logs, and error messages.
 */
public final class CliSecretRedactor {
    private static final Pattern URI_CREDENTIALS = Pattern.compile(
        "([a-zA-Z][a-zA-Z0-9+.-]*://)([^/@\\s:]+):([^/@\\s]+)@");
    private static final Pattern KEY_VALUE_SECRET = Pattern.compile(
        "(?i)(password|passwd|secret|token|apikey|api_key)([\"']?\\s*[:=]\\s*)(\"[^\"]*\"|'[^']*'|\\S+)");
    private static final Pattern AUTH_HEADER = Pattern.compile(
        "(?i)(authorization[\"']?\\s*[:=]\\s*)(basic|bearer)\\s+[A-Za-z0-9._~+/=-]+");

    private CliSecretRedactor() {
    }

    public static String redact(String input) {
        if (input == null || input.isEmpty()) {
            return input == null ? "" : "";
        }
        String sanitized = URI_CREDENTIALS.matcher(input).replaceAll("$1[REDACTED]:[REDACTED]@");
        sanitized = AUTH_HEADER.matcher(sanitized).replaceAll("$1$2 [REDACTED]");
        sanitized = KEY_VALUE_SECRET.matcher(sanitized).replaceAll("$1$2[REDACTED]");
        return sanitized;
    }
}
