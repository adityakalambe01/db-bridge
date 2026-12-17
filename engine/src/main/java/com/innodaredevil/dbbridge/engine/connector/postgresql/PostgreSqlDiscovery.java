package com.innodaredevil.dbbridge.engine.connector.postgresql;

import java.util.List;
import java.util.Map;

public record PostgreSqlDiscovery(
    List<String> namespaces,
    List<PostgreSqlTable> tables
) {
    public PostgreSqlDiscovery {
        namespaces = List.copyOf(namespaces);
        tables = List.copyOf(tables);
    }

    public record PostgreSqlTable(
        String namespace,
        String name,
        String type,
        List<PostgreSqlColumn> columns,
        List<PostgreSqlKey> primaryKeys,
        List<PostgreSqlIndex> indexes,
        List<PostgreSqlConstraint> constraints
    ) {
        public PostgreSqlTable {
            columns = List.copyOf(columns);
            primaryKeys = List.copyOf(primaryKeys);
            indexes = List.copyOf(indexes);
            constraints = List.copyOf(constraints);
        }
    }

    public record PostgreSqlColumn(
        String name,
        String dataType,
        String nativeType,
        int position,
        boolean nullable,
        boolean identity,
        Object defaultValue
    ) {
        public PostgreSqlColumn {
            if (defaultValue instanceof CharSequence) {
                defaultValue = defaultValue.toString();
            }
        }
    }

    public record PostgreSqlKey(String name, String column, int position) {
    }

    public record PostgreSqlIndex(
        String name,
        String column,
        boolean unique,
        boolean primary
    ) {
    }

    public record PostgreSqlConstraint(
        String name,
        String type,
        Map<String, Object> vendorMetadata
    ) {
        public PostgreSqlConstraint {
            vendorMetadata = Map.copyOf(vendorMetadata);
        }
    }
}
