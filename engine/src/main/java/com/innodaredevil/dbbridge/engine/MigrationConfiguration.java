package com.innodaredevil.dbbridge.engine;

import java.time.Instant;
import java.util.UUID;

public record MigrationConfiguration(
    int configurationVersion,
    UUID id,
    Instant updatedAtUtc,
    SecretReference sourceSecret,
    SecretReference targetSecret
) {
    public MigrationConfiguration {
        if (configurationVersion != 1) {
            throw new IllegalArgumentException(
                "Unsupported migration configuration major version: " + configurationVersion);
        }
        if (id == null) {
            throw new IllegalArgumentException("Migration configuration id is required");
        }
        if (updatedAtUtc == null) {
            throw new IllegalArgumentException("Migration configuration timestamp is required");
        }
    }

    public record SecretReference(String secretId) {
        public SecretReference {
            if (secretId == null || secretId.isBlank()) {
                throw new IllegalArgumentException("Secret reference id is required");
            }
        }
    }
}
