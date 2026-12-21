package com.innodaredevil.dbbridge.engine.connector.h2;

final class H2Identifiers {
    private H2Identifiers() {}

    static String quote(String identifier) {
        if (identifier == null || identifier.isBlank() || identifier.indexOf('\0') >= 0) {
            throw H2Config.configuration("H2 identifier is invalid");
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    static String qualified(String schema, String table) {
        String effectiveSchema = (schema == null || schema.isBlank()) ? "PUBLIC" : schema;
        return quote(effectiveSchema) + "." + quote(table);
    }
}
