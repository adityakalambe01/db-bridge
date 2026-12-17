package com.innodaredevil.dbbridge.engine.connector.mysql;

import java.util.List;
import java.util.Map;

public record MySqlDiscovery(List<String> namespaces, List<MySqlTable> tables) {
    public MySqlDiscovery {
        namespaces = List.copyOf(namespaces);
        tables = List.copyOf(tables);
    }

    public record MySqlTable(
        String namespace,
        String name,
        String type,
        List<MySqlColumn> columns,
        List<MySqlKey> primaryKeys,
        List<MySqlIndex> indexes,
        List<MySqlConstraint> constraints
    ) {
        public MySqlTable {
            columns = List.copyOf(columns);
            primaryKeys = List.copyOf(primaryKeys);
            indexes = List.copyOf(indexes);
            constraints = List.copyOf(constraints);
        }
    }

    public record MySqlColumn(
        String name, String dataType, String nativeType, int position,
        boolean nullable, boolean identity, Object defaultValue,
        Map<String, Object> vendorMetadata
    ) {
        public MySqlColumn {
            vendorMetadata = java.util.Collections.unmodifiableMap(
                new java.util.LinkedHashMap<>(vendorMetadata));
        }
    }

    public record MySqlKey(String name, String column, int position) {}

    public record MySqlIndex(
        String name, String column, boolean unique, boolean primary
    ) {}

    public record MySqlConstraint(
        String name, String type, Map<String, Object> vendorMetadata
    ) {
        public MySqlConstraint {
            vendorMetadata = java.util.Collections.unmodifiableMap(
                new java.util.LinkedHashMap<>(vendorMetadata));
        }
    }
}
