package com.innodaredevil.dbbridge.engine.schema;

import java.util.List;
import java.util.Map;

/**
 * Immutable canonical namespace (database schema) containing tables.
 */
public record NamespaceDefinition(
    String name,
    List<TableDefinition> tables,
    Map<String, String> vendorMetadata
) {
    public NamespaceDefinition {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Namespace name is required");
        }
        tables = tables == null ? List.of() : List.copyOf(tables);
        vendorMetadata = ColumnType.sortedCopy(vendorMetadata);
    }
}
