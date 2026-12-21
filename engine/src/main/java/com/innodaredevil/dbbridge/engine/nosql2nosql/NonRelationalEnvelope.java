package com.innodaredevil.dbbridge.engine.nosql2nosql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.List;
import java.util.Map;

/**
 * Family-neutral non-relational record envelope that preserves nested payloads,
 * explicit nulls vs missing keys, binary data, and optional family-specific metadata
 * without flattening everything into relational columns.
 */
public record NonRelationalEnvelope(
    int version,
    String sourceProvider,
    ConnectorFamily sourceFamily,
    String namespace,
    String entity,
    String recordId,
    Map<String, Object> payload,
    Map<String, String> metadata,
    Long ttlSeconds,
    String revision,
    VectorMeta vectorMeta,
    GraphMeta graphMeta
) {
    public static final int CURRENT_VERSION = 1;

    public NonRelationalEnvelope {
        if (version < 1) {
            throw new IllegalArgumentException("Envelope version must be >= 1");
        }
        if (sourceProvider == null || sourceProvider.isBlank()) {
            throw new IllegalArgumentException("sourceProvider is required");
        }
        if (sourceFamily == null) {
            throw new IllegalArgumentException("sourceFamily is required");
        }
        if (entity == null || entity.isBlank()) {
            throw new IllegalArgumentException("entity is required");
        }
        if (recordId == null || recordId.isBlank()) {
            throw new IllegalArgumentException("recordId is required");
        }
        payload = payload == null ? Map.of() : java.util.Collections.unmodifiableMap(
            new java.util.LinkedHashMap<>(payload));
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public record VectorMeta(int dimensions, String distanceMetric) {
        public VectorMeta {
            if (dimensions <= 0) {
                throw new IllegalArgumentException("Vector dimensions must be > 0");
            }
            if (distanceMetric == null || distanceMetric.isBlank()) {
                throw new IllegalArgumentException("Vector distanceMetric is required");
            }
        }
    }

    public record GraphMeta(
        String kind,
        List<String> labels,
        String startVertexId,
        String endVertexId
    ) {
        public GraphMeta {
            if (kind == null || kind.isBlank()) {
                throw new IllegalArgumentException("GraphMeta kind is required");
            }
            labels = labels == null ? List.of() : List.copyOf(labels);
        }
    }

    public List<String> portableMetadataKeys() {
        return metadata.keySet().stream()
            .filter(k -> !k.startsWith("vendor."))
            .sorted()
            .toList();
    }

    public List<String> providerSpecificMetadataKeys() {
        return metadata.keySet().stream()
            .filter(k -> k.startsWith("vendor."))
            .sorted()
            .toList();
    }
}
