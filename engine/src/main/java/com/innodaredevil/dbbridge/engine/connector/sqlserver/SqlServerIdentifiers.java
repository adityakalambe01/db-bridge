package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import java.util.List;
import java.util.stream.Collectors;

final class SqlServerIdentifiers {
    private SqlServerIdentifiers() {}

    static String quote(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw SqlServerConfig.configuration("SQL Server identifier is required");
        }
        return "[" + identifier.replace("]", "]]") + "]";
    }

    static String qualified(String schema, String table) {
        return quote(schema) + "." + quote(table);
    }

    static String qualifiedDatabaseObject(String database, String schema, String table) {
        return quote(database) + "." + quote(schema) + "." + quote(table);
    }

    static String pagedSelectSql(
        String schema, String table, List<String> orderByColumns
    ) {
        if (orderByColumns == null || orderByColumns.isEmpty()) {
            throw SqlServerConfig.configuration(
                "SQL Server OFFSET/FETCH paging requires at least one ORDER BY column");
        }
        String orderBy = orderByColumns.stream()
            .map(SqlServerIdentifiers::quote)
            .collect(Collectors.joining(", "));
        return "SELECT * FROM " + qualified(schema, table)
            + " ORDER BY " + orderBy
            + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
    }
}
