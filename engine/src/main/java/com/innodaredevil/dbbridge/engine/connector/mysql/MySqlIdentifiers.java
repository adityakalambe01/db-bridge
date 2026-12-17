package com.innodaredevil.dbbridge.engine.connector.mysql;

final class MySqlIdentifiers {
    private MySqlIdentifiers() {}

    static String quote(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw MySqlConfig.configuration("MySQL identifier is required");
        }
        return "`" + identifier.replace("`", "``") + "`";
    }

    static String qualified(String namespace, String table) {
        return quote(namespace) + "." + quote(table);
    }
}
