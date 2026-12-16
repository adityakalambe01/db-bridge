package com.innodaredevil.dbbridge.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

class MigrationConfigurationTest {
    private final ObjectMapper objectMapper = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void serializesAndRestoresVersionOneConfigurationWithoutCredentials() throws Exception {
        MigrationConfiguration config = new MigrationConfiguration(
            1,
            UUID.fromString("7f97d6af-5e33-4ef7-88c3-91a2773ef8a4"),
            Instant.parse("2026-12-16T00:00:00Z"),
            new MigrationConfiguration.SecretReference("source-primary"),
            new MigrationConfiguration.SecretReference("target-primary")
        );
        String json = objectMapper.writeValueAsString(config);
        assertTrue(json.contains("\"configurationVersion\":1"));
        assertTrue(json.contains("source-primary"));
        assertFalse(json.contains("password"));
        assertEquals(config, objectMapper.readValue(json, MigrationConfiguration.class));
    }

    @Test
    void rejectsUnsupportedMajorVersions() {
        assertThrows(IllegalArgumentException.class, () ->
            new MigrationConfiguration(
                2,
                UUID.fromString("7f97d6af-5e33-4ef7-88c3-91a2773ef8a4"),
                Instant.parse("2026-12-16T00:00:00Z"),
                null,
                null
            ));
    }

    @Test
    void rejectsMissingIdentityTimestampAndSecretReference() {
        assertThrows(IllegalArgumentException.class, () ->
            new MigrationConfiguration(1, null, Instant.now(), null, null));
        assertThrows(IllegalArgumentException.class, () ->
            new MigrationConfiguration(1, UUID.randomUUID(), null, null, null));
        assertThrows(IllegalArgumentException.class, () ->
            new MigrationConfiguration.SecretReference(" "));
    }

    @Test
    void rejectsUnknownConfigurationVersionDuringDeserialization() {
        assertThrows(JsonMappingException.class, () -> objectMapper.readValue("""
            {"configurationVersion":2,"id":"7f97d6af-5e33-4ef7-88c3-91a2773ef8a4",
            "updatedAtUtc":"2026-12-16T00:00:00Z",
            "sourceSecret":{"secretId":"source"},"targetSecret":{"secretId":"target"}}
            """, MigrationConfiguration.class));
    }
}
