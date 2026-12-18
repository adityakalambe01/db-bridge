package com.innodaredevil.dbbridge.engine.connector;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class ConnectionSecretRedactor {
    private static final Pattern URI_CREDENTIALS =
        Pattern.compile("(?i)([a-z][a-z0-9+.-]*://[^:/@]+:)[^@/]+@", Pattern.CASE_INSENSITIVE);

    private ConnectionSecretRedactor() {
    }

    public static String redact(String value) {
        if (value == null) {
            return null;
        }
        return URI_CREDENTIALS.matcher(value).replaceAll("$1***@")
            .replaceAll("(?i)(password|passwd|pwd|secret|token|authorization)=[^&;\\s]+", "$1=***");
    }

    public static Map<String, String> redactOptions(Map<String, String> options) {
        if (options == null) {
            return Map.of();
        }
        var copy = new java.util.LinkedHashMap<String, String>();
        options.forEach((name, value) -> copy.put(name,
            isSensitive(name) ? "***" : redact(value)));
        return Map.copyOf(copy);
    }

    public static boolean isSensitive(String name) {
        String normalized = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return normalized.contains("password") || normalized.contains("passwd")
            || normalized.contains("secret") || normalized.contains("token")
            || normalized.equals("pwd") || normalized.contains("apikey")
            || normalized.contains("authorization");
    }
}
