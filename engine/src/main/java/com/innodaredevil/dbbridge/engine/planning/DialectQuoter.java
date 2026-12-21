package com.innodaredevil.dbbridge.engine.planning;

import java.util.Locale;

/**
 * Target-owned identifier quoting with proper embedded quote escaping.
 */
public final class DialectQuoter {
    private DialectQuoter() {
    }

    public static String quote(String providerId, String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Identifier cannot be blank");
        }
        String provider = providerId == null ? "" : providerId.trim().toLowerCase(Locale.ROOT);
        return switch (provider) {
            case "mysql", "mariadb" -> "`" + identifier.replace("`", "``") + "`";
            case "postgresql", "sqlite" -> "\"" + identifier.replace("\"", "\"\"") + "\"";
            default -> throw new IllegalArgumentException(
                "Unsupported SQL dialect for identifier quoting: " + providerId);
        };
    }

    public static String qualify(String providerId, String namespace, String table) {
        String provider = providerId == null ? "" : providerId.trim().toLowerCase(Locale.ROOT);
        if ("sqlite".equals(provider) || namespace == null || namespace.isBlank()) {
            return quote(provider, table);
        }
        return quote(provider, namespace) + "." + quote(provider, table);
    }
}
