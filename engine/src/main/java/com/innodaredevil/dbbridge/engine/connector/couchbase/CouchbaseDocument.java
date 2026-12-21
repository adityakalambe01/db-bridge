package com.innodaredevil.dbbridge.engine.connector.couchbase;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;

public record CouchbaseDocument(
    String id,
    long cas,
    Map<String, Object> body
) {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public CouchbaseDocument {
        if (id == null || id.isBlank()) {
            throw CouchbaseErrors.dataError("COUCHBASE_EMPTY_ID",
                "Couchbase document id is required");
        }
        body = body == null ? Map.of() : Map.copyOf(body);
    }

    public int serializedSize() {
        try {
            return id.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                + Long.BYTES
                + MAPPER.writeValueAsBytes(body).length;
        } catch (JsonProcessingException error) {
            throw CouchbaseErrors.dataError("COUCHBASE_SERIALIZATION",
                "Couchbase document could not be serialized to JSON");
        }
    }
}
