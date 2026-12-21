package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;

public record CouchDbDocument(
    String id,
    String rev,
    Map<String, Object> body
) {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public CouchDbDocument {
        if (id == null || id.isBlank()) {
            throw CouchDbErrors.dataError("COUCHDB_EMPTY_ID", "CouchDB document _id is required");
        }
        body = body == null ? Map.of() : Map.copyOf(body);
    }

    public Map<String, Object> toJsonMap(boolean includeRev) {
        Map<String, Object> out = new LinkedHashMap<>(body);
        out.put("_id", id);
        if (includeRev && rev != null && !rev.isBlank()) {
            out.put("_rev", rev);
        } else {
            out.remove("_rev");
        }
        return out;
    }

    public int serializedSize() {
        try {
            return MAPPER.writeValueAsBytes(toJsonMap(true)).length;
        } catch (JsonProcessingException error) {
            throw CouchDbErrors.dataError(
                "COUCHDB_SERIALIZATION", "CouchDB document could not be serialized to JSON");
        }
    }
}
