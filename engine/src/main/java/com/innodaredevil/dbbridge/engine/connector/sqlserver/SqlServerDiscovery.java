package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record SqlServerDiscovery(
    List<String> namespaces,
    List<SqlServerTable> tables,
    List<TypeWarning> warnings
) {
    public SqlServerDiscovery {
        namespaces = List.copyOf(namespaces);
        tables = List.copyOf(tables);
        warnings = List.copyOf(warnings);
    }

    public record SqlServerTable(
        String namespace,
        String name,
        String type,
        List<SqlServerColumn> columns,
        List<SqlServerKey> primaryKeys,
        List<SqlServerIndex> indexes,
        List<SqlServerConstraint> constraints,
        Map<String, Object> vendorMetadata
    ) {
        public SqlServerTable {
            columns = List.copyOf(columns);
            primaryKeys = List.copyOf(primaryKeys);
            indexes = List.copyOf(indexes);
            constraints = List.copyOf(constraints);
            vendorMetadata = Collections.unmodifiableMap(new LinkedHashMap<>(vendorMetadata));
        }
    }

    public record SqlServerColumn(
        String name, String dataType, String nativeType, int position,
        boolean nullable, boolean identity, boolean computed, Object defaultValue,
        Map<String, Object> vendorMetadata
    ) {
        public SqlServerColumn {
            vendorMetadata = Collections.unmodifiableMap(new LinkedHashMap<>(vendorMetadata));
        }
    }

    public record SqlServerKey(String name, String column, int position) {}

    public record SqlServerIndex(
        String name, String column, boolean unique, boolean primary
    ) {}

    public record SqlServerConstraint(
        String name, String type, Map<String, Object> vendorMetadata
    ) {
        public SqlServerConstraint {
            vendorMetadata = Collections.unmodifiableMap(new LinkedHashMap<>(vendorMetadata));
        }
    }

    public record TypeWarning(
        String namespace, String table, String column, String nativeType, String code, String detail
    ) {}
}
