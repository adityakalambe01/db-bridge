package com.innodaredevil.dbbridge.connection;

import java.util.List;
import java.util.Map;

public final class DiscoveryDtos {
    private DiscoveryDtos() {
    }

    public record Response(
        String provider,
        List<String> namespaces,
        List<Entity> entities,
        List<Relationship> relationships,
        List<String> warnings,
        Map<String, Object> metadata
    ) {
        public Response {
            namespaces = List.copyOf(namespaces);
            entities = List.copyOf(entities);
            relationships = List.copyOf(relationships);
            warnings = List.copyOf(warnings);
            metadata = Map.copyOf(metadata);
        }
    }

    public record Entity(
        String namespace,
        String name,
        String type,
        List<Field> fields,
        List<String> primaryKeys,
        List<String> indexes
    ) {
        public Entity {
            fields = List.copyOf(fields);
            primaryKeys = List.copyOf(primaryKeys);
            indexes = List.copyOf(indexes);
        }
    }

    public record Field(
        String name,
        String dataType,
        String nativeType,
        int position,
        boolean nullable,
        double samplingConfidence
    ) {
    }

    public record Relationship(
        String sourceEntity,
        String targetEntity,
        String sourceField,
        String targetField,
        String type
    ) {
    }
}
