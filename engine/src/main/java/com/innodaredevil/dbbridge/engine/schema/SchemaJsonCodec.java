package com.innodaredevil.dbbridge.engine.schema;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

/**
 * Deterministic JSON serializer/deserializer for canonical schema snapshots.
 */
public final class SchemaJsonCodec {
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
        .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
        .build();

    private SchemaJsonCodec() {
    }

    public static String toJson(RelationalSchema schema) {
        SchemaValidator.assertValid(schema);
        try {
            return MAPPER.writeValueAsString(schema);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Failed to serialize canonical schema", error);
        }
    }

    public static RelationalSchema fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Schema JSON cannot be blank");
        }
        try {
            RelationalSchema schema = MAPPER.readValue(json, RelationalSchema.class);
            if (!SchemaCompatibility.isVersionSupported(schema.schemaVersion())) {
                throw new IllegalArgumentException(
                    "Unsupported canonical schema version: " + schema.schemaVersion());
            }
            SchemaValidator.assertValid(schema);
            return schema;
        } catch (JsonProcessingException error) {
            throw new IllegalArgumentException("Invalid canonical schema JSON", error);
        }
    }
}
