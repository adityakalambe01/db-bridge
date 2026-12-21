package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Persists a versioned {@link DocumentMappingSpec} with a deterministic SHA-256
 * checksum so resumed migrations never silently drift to a different mapping.
 */
public record DocumentMappingSnapshot(
    int version,
    String specJson,
    String sha256
) {
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
        .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
        .build();

    public static DocumentMappingSnapshot capture(DocumentMappingSpec spec) {
        try {
            String json = MAPPER.writeValueAsString(spec);
            return new DocumentMappingSnapshot(spec.version(), json, hash(json));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Failed to serialize DocumentMappingSpec", error);
        }
    }

    public DocumentMappingSpec restore() {
        String actualHash = hash(specJson);
        if (!actualHash.equals(sha256)) {
            throw new IllegalArgumentException(
                "Mapping snapshot checksum mismatch; expected " + sha256 + " but got " + actualHash);
        }
        try {
            return MAPPER.readValue(specJson, DocumentMappingSpec.class);
        } catch (JsonProcessingException error) {
            throw new IllegalArgumentException("Failed to deserialize DocumentMappingSpec", error);
        }
    }

    private static String hash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }
}
