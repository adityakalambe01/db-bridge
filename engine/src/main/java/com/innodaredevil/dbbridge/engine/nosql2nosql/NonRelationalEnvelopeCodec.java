package com.innodaredevil.dbbridge.engine.nosql2nosql;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

/**
 * Versioned JSON round-trip serializer for {@link NonRelationalEnvelope}.
 * Preserves explicit null entries, vector/graph extensions, TTL, revisions, and vendor metadata.
 */
public final class NonRelationalEnvelopeCodec {
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
        .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
        .build();

    private NonRelationalEnvelopeCodec() {}

    public static String toJson(NonRelationalEnvelope envelope) {
        if (envelope == null) {
            throw new IllegalArgumentException("envelope is required");
        }
        try {
            return MAPPER.writeValueAsString(envelope);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Failed to serialize NonRelationalEnvelope", error);
        }
    }

    public static NonRelationalEnvelope fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("json is required");
        }
        try {
            return MAPPER.readValue(json, NonRelationalEnvelope.class);
        } catch (JsonProcessingException error) {
            throw new IllegalArgumentException("Failed to deserialize NonRelationalEnvelope", error);
        }
    }
}
