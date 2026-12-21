package com.innodaredevil.dbbridge.engine.schema;

import java.util.List;
import java.util.Map;

/**
 * Canonical key, constraint, and index definitions for a relational table.
 * Composite keys and vendor metadata are preserved without JDBC dependencies.
 */
public final class TableConstraints {
    private TableConstraints() {
    }

    public enum ForeignKeyAction {
        NO_ACTION,
        RESTRICT,
        CASCADE,
        SET_NULL,
        SET_DEFAULT
    }

    public record PrimaryKey(String name, List<String> columns) {
        public PrimaryKey {
            columns = requireNonEmptyColumns(columns, "Primary key");
        }
    }

    public record UniqueConstraint(String name, List<String> columns) {
        public UniqueConstraint {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Unique constraint name is required");
            }
            columns = requireNonEmptyColumns(columns, "Unique constraint");
        }
    }

    public record ForeignKey(
        String name,
        List<String> columns,
        String targetNamespace,
        String targetTable,
        List<String> targetColumns,
        ForeignKeyAction onUpdate,
        ForeignKeyAction onDelete,
        boolean deferrable,
        Map<String, String> vendorMetadata
    ) {
        public ForeignKey {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Foreign key name is required");
            }
            columns = requireNonEmptyColumns(columns, "Foreign key");
            if (targetTable == null || targetTable.isBlank()) {
                throw new IllegalArgumentException("Foreign key targetTable is required");
            }
            targetColumns = requireNonEmptyColumns(targetColumns, "Foreign key target");
            if (columns.size() != targetColumns.size()) {
                throw new IllegalArgumentException(
                    "Foreign key column count (" + columns.size()
                        + ") must match target column count (" + targetColumns.size() + ")");
            }
            onUpdate = onUpdate == null ? ForeignKeyAction.NO_ACTION : onUpdate;
            onDelete = onDelete == null ? ForeignKeyAction.NO_ACTION : onDelete;
            vendorMetadata = ColumnType.sortedCopy(vendorMetadata);
        }
    }

    public record Index(
        String name,
        List<String> columns,
        boolean unique,
        String indexType,
        String filterExpression,
        Map<String, String> vendorMetadata
    ) {
        public Index {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Index name is required");
            }
            columns = requireNonEmptyColumns(columns, "Index");
            vendorMetadata = ColumnType.sortedCopy(vendorMetadata);
        }
    }

    private static List<String> requireNonEmptyColumns(List<String> columns, String label) {
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException(label + " must contain at least one column");
        }
        List<String> copy = List.copyOf(columns);
        for (String column : copy) {
            if (column == null || column.isBlank()) {
                throw new IllegalArgumentException(label + " column name cannot be blank");
            }
        }
        return copy;
    }
}
