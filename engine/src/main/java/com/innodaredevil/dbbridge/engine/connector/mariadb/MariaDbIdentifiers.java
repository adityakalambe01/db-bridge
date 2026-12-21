package com.innodaredevil.dbbridge.engine.connector.mariadb;

final class MariaDbIdentifiers {
    private MariaDbIdentifiers() {}

    static String quote(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw MariaDbConfig.configuration("MariaDB identifier is required");
        }
        return "`" + identifier.replace("`", "``") + "`";
    }

    static String qualified(String namespace, String table) {
        return quote(namespace) + "." + quote(table);
    }
}
