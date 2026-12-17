package com.innodaredevil.dbbridge.engine.connector.postgresql;

final class PostgreSqlIdentifiers {
    private PostgreSqlIdentifiers() {
    }

    static String quote(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw PostgreSqlConfig.configuration("PostgreSQL identifier is required");
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    static String qualified(String namespace, String table) {
        return quote(namespace) + "." + quote(table);
    }
}
