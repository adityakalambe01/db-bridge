package com.innodaredevil.dbbridge.engine.schema;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Immutable canonical column type carrying both the normalized logical type
 * and original vendor metadata so lossy or unsupported constructs remain visible.
 */
public record ColumnType(
    LogicalType logicalType,
    String nativeType,
    Integer length,
    Integer precision,
    Integer scale,
    Boolean withTimeZone,
    ColumnType elementType,
    List<String> enumValues,
    Map<String, String> vendorMetadata
) {
    public ColumnType {
        if (logicalType == null) {
            throw new IllegalArgumentException("Column logicalType is required");
        }
        if (nativeType == null || nativeType.isBlank()) {
            throw new IllegalArgumentException("Column nativeType is required");
        }
        if (length != null && length < 0) {
            throw new IllegalArgumentException("Column length cannot be negative");
        }
        if (precision != null && precision < 0) {
            throw new IllegalArgumentException("Column precision cannot be negative");
        }
        if (scale != null && scale < 0) {
            throw new IllegalArgumentException("Column scale cannot be negative");
        }
        if (precision != null && scale != null && scale > precision) {
            throw new IllegalArgumentException(
                "Column scale (" + scale + ") cannot exceed precision (" + precision + ")");
        }
        enumValues = enumValues == null ? List.of() : List.copyOf(enumValues);
        vendorMetadata = sortedCopy(vendorMetadata);
    }

    public static ColumnType of(LogicalType logicalType, String nativeType) {
        return new ColumnType(logicalType, nativeType, null, null, null, null, null, List.of(), Map.of());
    }

    public static ColumnType sized(LogicalType logicalType, String nativeType, int length) {
        return new ColumnType(logicalType, nativeType, length, null, null, null, null, List.of(), Map.of());
    }

    public static ColumnType decimal(String nativeType, int precision, int scale) {
        return new ColumnType(
            LogicalType.DECIMAL, nativeType, null, precision, scale, null, null, List.of(), Map.of());
    }

    public static ColumnType array(String nativeType, ColumnType elementType) {
        if (elementType == null) {
            throw new IllegalArgumentException("Array elementType is required");
        }
        return new ColumnType(
            LogicalType.ARRAY, nativeType, null, null, null, null, elementType, List.of(), Map.of());
    }

    static Map<String, String> sortedCopy(Map<String, String> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new TreeMap<>(source));
    }
}
