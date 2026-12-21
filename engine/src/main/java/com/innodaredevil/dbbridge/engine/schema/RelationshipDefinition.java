package com.innodaredevil.dbbridge.engine.schema;

import java.util.List;

/**
 * Explicit directional relationship model between two relational tables.
 */
public record RelationshipDefinition(
    String name,
    String sourceNamespace,
    String sourceTable,
    List<String> sourceColumns,
    String targetNamespace,
    String targetTable,
    List<String> targetColumns,
    Cardinality cardinality,
    boolean identifying
) {
    public RelationshipDefinition {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Relationship name is required");
        }
        if (sourceTable == null || sourceTable.isBlank()) {
            throw new IllegalArgumentException("Relationship sourceTable is required");
        }
        if (targetTable == null || targetTable.isBlank()) {
            throw new IllegalArgumentException("Relationship targetTable is required");
        }
        if (cardinality == null) {
            throw new IllegalArgumentException("Relationship cardinality is required");
        }
        sourceColumns = copyNonEmpty(sourceColumns, "sourceColumns");
        targetColumns = copyNonEmpty(targetColumns, "targetColumns");
        if (sourceColumns.size() != targetColumns.size()) {
            throw new IllegalArgumentException(
                "Relationship sourceColumns and targetColumns must have the same size");
        }
    }

    public enum Cardinality {
        ONE_TO_ONE,
        ONE_TO_MANY,
        MANY_TO_ONE,
        MANY_TO_MANY
    }

    private static List<String> copyNonEmpty(List<String> columns, String field) {
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("Relationship " + field + " cannot be empty");
        }
        return List.copyOf(columns);
    }
}
