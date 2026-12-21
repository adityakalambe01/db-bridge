package com.innodaredevil.dbbridge.engine.schema;

import java.util.Map;

/**
 * Immutable canonical column definition free of JDBC or framework annotations.
 */
public record ColumnDefinition(
    String name,
    ColumnType type,
    boolean nullable,
    String defaultExpression,
    GeneratedBehavior generated,
    int ordinalPosition,
    String comment,
    Map<String, String> vendorMetadata
) {
    public ColumnDefinition {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Column name is required");
        }
        if (type == null) {
            throw new IllegalArgumentException("Column type is required");
        }
        if (ordinalPosition < 1) {
            throw new IllegalArgumentException("Column ordinalPosition must be >= 1");
        }
        generated = generated == null ? GeneratedBehavior.NONE : generated;
        vendorMetadata = ColumnType.sortedCopy(vendorMetadata);
    }

    public static ColumnDefinition simple(
        String name,
        ColumnType type,
        boolean nullable,
        int ordinalPosition
    ) {
        return new ColumnDefinition(
            name, type, nullable, null, GeneratedBehavior.NONE, ordinalPosition, null, Map.of());
    }

    public enum GeneratedBehavior {
        NONE,
        AUTO_INCREMENT,
        IDENTITY_ALWAYS,
        IDENTITY_BY_DEFAULT,
        COMPUTED_STORED,
        COMPUTED_VIRTUAL,
        SEQUENCE
    }
}
