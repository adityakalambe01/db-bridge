package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CliSecretSafetyTest {
    @TempDir
    Path tempDir;

    @Test
    void redactsUriCredentialsHeadersAndKeyValueSecrets() {
        String raw = "Failed connecting to postgres://alice:supersecret@db.internal:5432/app "
            + "with password=myPass123 token=\"abc.def\" Authorization: Bearer eyJhbGci";
        String redacted = CliSecretRedactor.redact(raw);
        assertFalse(redacted.contains("supersecret"));
        assertFalse(redacted.contains("myPass123"));
        assertFalse(redacted.contains("abc.def"));
        assertFalse(redacted.contains("eyJhbGci"));
        assertTrue(redacted.contains("[REDACTED]"));
    }

    @Test
    void resolvesOnlyEnvReferences() {
        Map<String, String> env = Map.of("DB_PASS", "resolved-secret");
        CliSecretResolver resolver = new CliSecretResolver(env::get);
        assertEquals("resolved-secret", resolver.resolve("env:DB_PASS"));
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve("plain:secret"));
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve("env:bad-name"));
        assertThrows(IllegalStateException.class, () -> resolver.resolve("env:MISSING_VAR"));
    }

    @Test
    void rejectsSymlinksAndOverlyPermissiveConfigFiles() throws Exception {
        Path realFile = tempDir.resolve("config.json");
        Files.writeString(realFile, "{}");
        try {
            Files.setPosixFilePermissions(realFile, Set.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE,
                PosixFilePermission.OTHERS_READ));
            assertThrows(IllegalArgumentException.class,
                () -> CliSecretResolver.validateConfigFile(realFile));

            Files.setPosixFilePermissions(realFile, Set.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE));
            CliSecretResolver.validateConfigFile(realFile);
        } catch (UnsupportedOperationException ignored) {
            // Non-POSIX filesystem fallback
        }

        Path symlink = tempDir.resolve("link.json");
        Files.createSymbolicLink(symlink, realFile);
        assertThrows(IllegalArgumentException.class,
            () -> CliSecretResolver.validateConfigFile(symlink));
    }
}
