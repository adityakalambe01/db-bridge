package com.innodaredevil.dbbridge.engine.connector.mariadb;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record MariaDbDiscovery(
    List<String> namespaces,
    List<MariaDbTable> tables,
    String serverVersion,
    String sqlMode
) {
    public MariaDbDiscovery {
        namespaces = List.copyOf(namespaces);
        tables = List.copyOf(tables);
        serverVersion = serverVersion == null ? "" : serverVersion;
        sqlMode = sqlMode == null ? "" : sqlMode;
    }

    public record MariaDbTable(
        String namespace,
        String name,
        String type,
        List<MariaDbColumn> columns,
        List<MariaDbKey> primaryKeys,
        List<MariaDbIndex> indexes,
        List<MariaDbConstraint> constraints
    ) {
        public MariaDbTable {
            columns = List.copyOf(columns);
            primaryKeys = List.copyOf(primaryKeys);
            indexes = List.copyOf(indexes);
            constraints = List.copyOf(constraints);
        }
    }

    public record MariaDbColumn(
        String name, String dataType, String nativeType, int position,
        boolean nullable, boolean identity, Object defaultValue,
        Map<String, Object> vendorMetadata
    ) {
        public MariaDbColumn {
            vendorMetadata = Collections.unmodifiableMap(new LinkedHashMap<>(vendorMetadata));
        }
    }

    public record MariaDbKey(String name, String column, int position) {}

    public record MariaDbIndex(
        String name, String column, boolean unique, boolean primary
    ) {}

    public record MariaDbConstraint(
        String name, String type, Map<String, Object> vendorMetadata
    ) {
        public MariaDbConstraint {
            vendorMetadata = Collections.unmodifiableMap(new LinkedHashMap<>(vendorMetadata));
        }
    }
}
