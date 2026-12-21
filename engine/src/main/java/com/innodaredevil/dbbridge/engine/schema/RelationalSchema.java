package com.innodaredevil.dbbridge.engine.schema;

import java.util.List;
import java.util.Map;

/**
 * Versioned canonical relational schema snapshot for a database.
 */
public record RelationalSchema(
    int schemaVersion,
    String providerId,
    String providerVersion,
    String databaseName,
    List<NamespaceDefinition> namespaces,
    List<RelationshipDefinition> relationships,
    Map<String, String> vendorMetadata
) {
    public static final int CURRENT_VERSION = 1;

    public RelationalSchema {
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("Schema version must be >= 1");
        }
        if (providerId == null || providerId.isBlank()) {
            throw new IllegalArgumentException("Schema providerId is required");
        }
        if (databaseName == null || databaseName.isBlank()) {
            throw new IllegalArgumentException("Schema databaseName is required");
        }
        namespaces = namespaces == null ? List.of() : List.copyOf(namespaces);
        relationships = relationships == null ? List.of() : List.copyOf(relationships);
        vendorMetadata = ColumnType.sortedCopy(vendorMetadata);
    }

    public List<TableDefinition> allTables() {
        return namespaces.stream()
            .flatMap(ns -> ns.tables().stream())
            .toList();
    }
}
