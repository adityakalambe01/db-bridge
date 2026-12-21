package com.innodaredevil.dbbridge.engine.nosql2sql;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Persists a versioned {@link DocumentShapeProfile} with a SHA-256 checksum
 * so resumed migrations never silently re-infer a different schema.
 */
public record DocumentProfileSnapshot(
    int version,
    String profileJson,
    String sha256
) {
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
        .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
        .build();

    public static DocumentProfileSnapshot capture(DocumentShapeProfile profile) {
        try {
            String json = MAPPER.writeValueAsString(profile);
            return new DocumentProfileSnapshot(profile.version(), json, hash(json));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Failed to serialize DocumentShapeProfile", error);
        }
    }

    public DocumentShapeProfile restore() {
        String actualHash = hash(profileJson);
        if (!actualHash.equals(sha256)) {
            throw new IllegalArgumentException(
                "Profile snapshot checksum mismatch; expected " + sha256 + " but got " + actualHash);
        }
        try {
            return MAPPER.readValue(profileJson, DocumentShapeProfile.class);
        } catch (JsonProcessingException error) {
            throw new IllegalArgumentException("Failed to deserialize DocumentShapeProfile", error);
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
