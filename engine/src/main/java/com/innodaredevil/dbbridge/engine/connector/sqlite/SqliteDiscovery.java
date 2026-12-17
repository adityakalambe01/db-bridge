package com.innodaredevil.dbbridge.engine.connector.sqlite;

import java.util.List;
import java.util.Map;

public record SqliteDiscovery(
    List<String> namespaces,
    List<SqliteTable> tables
) {
    public SqliteDiscovery {
        namespaces = List.copyOf(namespaces);
        tables = List.copyOf(tables);
    }

    public record SqliteTable(
        String namespace,
        String name,
        String type,
        List<SqliteColumn> columns,
        List<SqliteKey> primaryKeys,
        List<SqliteIndex> indexes,
        List<SqliteConstraint> constraints
    ) {
        public SqliteTable {
            columns = List.copyOf(columns);
            primaryKeys = List.copyOf(primaryKeys);
            indexes = List.copyOf(indexes);
            constraints = List.copyOf(constraints);
        }
    }

    public record SqliteColumn(
        String name, String dataType, String nativeType, int position,
        boolean nullable, boolean identity, Object defaultValue
    ) {}

    public record SqliteKey(String name, String column, int position) {}

    public record SqliteIndex(String name, String column, boolean unique, boolean primary) {}

    public record SqliteConstraint(
        String name, String type, Map<String, Object> vendorMetadata
    ) {
        public SqliteConstraint {
            vendorMetadata = Map.copyOf(vendorMetadata);
        }
    }
}
