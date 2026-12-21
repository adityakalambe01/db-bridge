package com.innodaredevil.dbbridge.engine.nosql2sql;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Versioned shape profile capturing heterogeneous document field coverage,
 * observed types, null-vs-absent frequencies, and sampling provenance.
 */
public record DocumentShapeProfile(
    int version,
    String sourceProvider,
    String namespace,
    String collection,
    long documentsScanned,
    boolean completeScan,
    boolean approximate,
    long truncatedDocuments,
    Map<String, FieldProfile> fields,
    List<String> warnings
) {
    public static final int CURRENT_VERSION = 1;

    public DocumentShapeProfile {
        if (version < 1) {
            throw new IllegalArgumentException("Profile version must be >= 1");
        }
        if (collection == null || collection.isBlank()) {
            throw new IllegalArgumentException("collection is required");
        }
        fields = fields == null ? Map.of() : Map.copyOf(fields);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public record FieldProfile(
        String path,
        long presentCount,
        long nullCount,
        long absentCount,
        Set<String> observedTypes,
        Set<String> arrayElementTypes,
        boolean hasNestedObjects,
        boolean hasArrays
    ) {
        public double coverageRatio(long totalDocuments) {
            if (totalDocuments <= 0) {
                return 0.0;
            }
            return (double) presentCount / totalDocuments;
        }

        public boolean isMixedType() {
            return observedTypes.size() > 1;
        }
    }

    public List<String> mixedTypePaths() {
        return fields.values().stream()
            .filter(FieldProfile::isMixedType)
            .map(FieldProfile::path)
            .sorted()
            .toList();
    }
}
