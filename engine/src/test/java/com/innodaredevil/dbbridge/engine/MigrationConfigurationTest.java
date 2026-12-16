package com.innodaredevil.dbbridge.engine;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MigrationConfigurationTest {
    @Test
    void acceptsVersionOneSecretReferencesWithoutCredentials() {
        MigrationConfiguration config = new MigrationConfiguration(
            1,
            UUID.fromString("7f97d6af-5e33-4ef7-88c3-91a2773ef8a4"),
            Instant.parse("2026-12-16T00:00:00Z"),
            new MigrationConfiguration.SecretReference("source-primary"),
            new MigrationConfiguration.SecretReference("target-primary")
        );
        assertTrue(config.toString().contains("source-primary"));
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
}
