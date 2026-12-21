package com.innodaredevil.dbbridge.engine.connector.h2;

import java.util.List;

public record H2Discovery(
    List<String> schemas,
    List<H2Table> tables
) {
    public H2Discovery {
        schemas = List.copyOf(schemas);
        tables = List.copyOf(tables);
    }

    public record H2Table(
        String schema,
        String name,
        String type,
        List<H2Column> columns,
        List<String> primaryKeys
    ) {
        public H2Table {
            columns = List.copyOf(columns);
            primaryKeys = List.copyOf(primaryKeys);
        }
    }

    public record H2Column(
        String name,
        String nativeType,
        int position,
        boolean nullable,
        boolean autoIncrement
    ) {}
}
