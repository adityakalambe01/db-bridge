package com.innodaredevil.dbbridge.engine.connector.sqlite;

final class SqliteIdentifiers {
    private SqliteIdentifiers() {}

    static String quote(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw SqliteConfig.configuration("SQLite identifier is required");
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    static String qualified(String table) {
        return "main." + quote(table);
    }
}
