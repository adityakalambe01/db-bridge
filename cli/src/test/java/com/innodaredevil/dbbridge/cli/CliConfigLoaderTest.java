package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CliConfigLoaderTest {
    @TempDir
    Path tempDir;

    @Test
    void parsesValidSchemaVersionOneConfig() throws Exception {
        Path file = tempDir.resolve("dbbridge.json");
        Files.writeString(file, """
            {
              "schemaVersion": 1,
              "apiUrl": "https://dbbridge.example.internal",
              "connectorId": "postgresql",
              "secretRef": "env:DB_PASSWORD"
            }
            """);
        try {
            Files.setPosixFilePermissions(file, Set.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE));
        } catch (UnsupportedOperationException ignored) {
            // Non-POSIX filesystem fallback
        }
        CliConfigLoader.CliConfig config = CliConfigLoader.load(file);
        assertEquals(1, config.schemaVersion());
        assertEquals("https://dbbridge.example.internal", config.apiUrl());
        assertEquals("postgresql", config.connectorId());
        assertEquals("env:DB_PASSWORD", config.secretRef());
    }

    @Test
    void rejectsUnsupportedSchemaVersionAndMissingVersion() {
        IllegalArgumentException badVersion = assertThrows(
            IllegalArgumentException.class,
            () -> CliConfigLoader.parse("{\"schemaVersion\": 99}"));
        assertTrue(badVersion.getMessage().contains("Unsupported config schemaVersion 99"));

        assertThrows(
            IllegalArgumentException.class,
            () -> CliConfigLoader.parse("{\"connectorId\": \"postgresql\"}"));
    }

    @Test
    void rejectsInlineSecretsAndNonEnvSecretRefs() {
        assertThrows(
            IllegalArgumentException.class,
            () -> CliConfigLoader.parse("{\"schemaVersion\":1,\"password\":\"leak\"}"));
        assertThrows(
            IllegalArgumentException.class,
            () -> CliConfigLoader.parse(
                "{\"schemaVersion\":1,\"apiUrl\":\"postgres://u:p@host/db\"}"));
        assertThrows(
            IllegalArgumentException.class,
            () -> CliConfigLoader.parse(
                "{\"schemaVersion\":1,\"secretRef\":\"plain:inline\"}"));
    }

    @Test
    void rejectsOversizedConfigFile() throws Exception {
        Path large = tempDir.resolve("huge.json");
        Files.writeString(large, "{" + "a".repeat(70_000) + "}");
        try {
            Files.setPosixFilePermissions(large, Set.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE));
        } catch (UnsupportedOperationException ignored) {
            // Non-POSIX filesystem fallback
        }
        assertThrows(IllegalArgumentException.class, () -> CliConfigLoader.load(large));
    }
}
