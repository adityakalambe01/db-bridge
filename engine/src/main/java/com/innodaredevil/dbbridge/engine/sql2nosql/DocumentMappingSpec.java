package com.innodaredevil.dbbridge.engine.sql2nosql;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Versioned relational-to-document mapping specification.
 * Validates target names, collisions, and explicit exclusion/ID policies before writes.
 */
public record DocumentMappingSpec(
    int version,
    String targetDatabase,
    List<TableMapping> tables,
    List<RelationshipPolicy> relationships,
    DuplicatePolicy duplicatePolicy,
    int maxDocumentBytes,
    int maxEmbeddedFanOut
) {
    public static final int CURRENT_VERSION = 1;
    public static final int DEFAULT_MAX_DOCUMENT_BYTES = 16 * 1024 * 1024;
    public static final int DEFAULT_MAX_EMBEDDED_FAN_OUT = 1000;

    public DocumentMappingSpec {
        if (version < 1) {
            throw new IllegalArgumentException("Mapping spec version must be >= 1");
        }
        if (targetDatabase == null || targetDatabase.isBlank()) {
            throw new IllegalArgumentException("Target database is required");
        }
        tables = tables == null ? List.of() : List.copyOf(tables);
        relationships = relationships == null ? List.of() : List.copyOf(relationships);
        duplicatePolicy = duplicatePolicy == null ? DuplicatePolicy.UPSERT : duplicatePolicy;
        if (maxDocumentBytes <= 0 || maxDocumentBytes > DEFAULT_MAX_DOCUMENT_BYTES) {
            throw new IllegalArgumentException("maxDocumentBytes must be between 1 and 16777216");
        }
        if (maxEmbeddedFanOut <= 0) {
            throw new IllegalArgumentException("maxEmbeddedFanOut must be >= 1");
        }
        validateTables(tables);
    }

    public enum IdStrategy {
        SCALAR_KEY,
        COMPOSITE_STRING,
        COMPOSITE_SHA256,
        GENERATED_UUID
    }

    public enum DuplicatePolicy {
        FAIL,
        SKIP,
        UPSERT
    }

    public enum RelationshipStrategy {
        REFERENCE,
        EMBED_ONE,
        EMBED_MANY,
        JUNCTION_COLLECTION
    }

    public record FieldMapping(
        String sourceColumn,
        String targetPath,
        boolean included,
        String typeOverride,
        String defaultValue
    ) {
        public FieldMapping {
            if (sourceColumn == null || sourceColumn.isBlank()) {
                throw new IllegalArgumentException("sourceColumn is required");
            }
            if (included && (targetPath == null || targetPath.isBlank())) {
                throw new IllegalArgumentException("targetPath is required for included field: " + sourceColumn);
            }
            if (included) {
                validateDocumentPath(targetPath);
            }
        }
    }

    public record TableMapping(
        String sourceNamespace,
        String sourceTable,
        String targetCollection,
        List<String> sourceKeyColumns,
        IdStrategy idStrategy,
        boolean preserveSourceKeyField,
        List<FieldMapping> fields,
        Map<String, String> metadata
    ) {
        public TableMapping {
            if (sourceTable == null || sourceTable.isBlank()) {
                throw new IllegalArgumentException("sourceTable is required");
            }
            if (targetCollection == null || targetCollection.isBlank()) {
                throw new IllegalArgumentException("targetCollection is required");
            }
            validateCollectionName(targetCollection);
            sourceKeyColumns = sourceKeyColumns == null ? List.of() : List.copyOf(sourceKeyColumns);
            idStrategy = idStrategy == null ? IdStrategy.SCALAR_KEY : idStrategy;
            fields = fields == null ? List.of() : List.copyOf(fields);
            metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
            validateFields(sourceTable, fields);
        }

        public String qualifiedSourceName() {
            return (sourceNamespace == null || sourceNamespace.isBlank())
                ? sourceTable : sourceNamespace + "." + sourceTable;
        }

        public List<String> excludedColumns() {
            return fields.stream()
                .filter(f -> !f.included())
                .map(FieldMapping::sourceColumn)
                .toList();
        }
    }

    public record RelationshipPolicy(
        String relationshipName,
        RelationshipStrategy strategy,
        String targetFieldOrCollection
    ) {
        public RelationshipPolicy {
            if (relationshipName == null || relationshipName.isBlank()) {
                throw new IllegalArgumentException("relationshipName is required");
            }
            if (strategy == null) {
                throw new IllegalArgumentException("strategy is required for " + relationshipName);
            }
            if (targetFieldOrCollection == null || targetFieldOrCollection.isBlank()) {
                throw new IllegalArgumentException(
                    "targetFieldOrCollection is required for " + relationshipName);
            }
        }
    }

    public static void validateCollectionName(String name) {
        if (name.startsWith("system.") || name.contains("$") || name.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Invalid or reserved collection name: " + name);
        }
    }

    public static void validateDocumentPath(String path) {
        if (path.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Document path contains NUL character: " + path);
        }
        String[] segments = path.split("\\.", -1);
        for (String segment : segments) {
            if (segment.isBlank()) {
                throw new IllegalArgumentException("Document path has empty segment: " + path);
            }
            if (segment.startsWith("$")) {
                throw new IllegalArgumentException("Reserved operator prefix in field path: " + path);
            }
        }
    }

    private static void validateTables(List<TableMapping> tables) {
        Set<String> sources = new HashSet<>();
        Set<String> targets = new HashSet<>();
        for (TableMapping table : tables) {
            if (!sources.add(table.qualifiedSourceName())) {
                throw new IllegalArgumentException(
                    "Duplicate source table mapping: " + table.qualifiedSourceName());
            }
            if (!targets.add(table.targetCollection())) {
                throw new IllegalArgumentException(
                    "Target collection collision: " + table.targetCollection());
            }
        }
    }

    private static void validateFields(String table, List<FieldMapping> fields) {
        Set<String> sourceCols = new HashSet<>();
        Set<String> targetPaths = new HashSet<>();
        for (FieldMapping field : fields) {
            if (!sourceCols.add(field.sourceColumn())) {
                throw new IllegalArgumentException(
                    "Duplicate source column in " + table + ": " + field.sourceColumn());
            }
            if (field.included() && !targetPaths.add(field.targetPath())) {
                throw new IllegalArgumentException(
                    "Target field path collision in " + table + ": " + field.targetPath());
            }
        }
    }
}
