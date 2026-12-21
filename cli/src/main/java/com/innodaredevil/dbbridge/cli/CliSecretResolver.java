package com.innodaredevil.dbbridge.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;
import java.util.function.Function;

/**
 * Resolves secret references from environment variables without storing
 * plaintext secrets in CLI arguments or config files.
 */
public final class CliSecretResolver {
    private final Function<String, String> envLookup;

    public CliSecretResolver() {
        this(System::getenv);
    }

    CliSecretResolver(Function<String, String> envLookup) {
        this.envLookup = envLookup;
    }

    public String resolve(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("Secret reference must not be blank");
        }
        if (!reference.startsWith("env:")) {
            throw new IllegalArgumentException(
                "Unsupported secret reference scheme; use env:VARIABLE_NAME");
        }
        String varName = reference.substring("env:".length()).trim();
        if (!varName.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid environment variable name in secret reference");
        }
        String value = envLookup.apply(varName);
        if (value == null || value.isEmpty()) {
            throw new IllegalStateException("Secret environment variable is not set: " + varName);
        }
        return value;
    }

    /**
     * Validates that a local config path is a regular file (not a symlink)
     * and does not grant group/other read or write permissions on POSIX systems.
     */
    public static void validateConfigFile(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("Config path is required");
        }
        if (Files.isSymbolicLink(path)) {
            throw new IllegalArgumentException("Config file must not be a symbolic link");
        }
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new IllegalArgumentException("Config file is missing or unreadable");
        }
        try {
            Set<PosixFilePermission> perms = Files.getPosixFilePermissions(path);
            if (perms.contains(PosixFilePermission.GROUP_READ)
                || perms.contains(PosixFilePermission.GROUP_WRITE)
                || perms.contains(PosixFilePermission.OTHERS_READ)
                || perms.contains(PosixFilePermission.OTHERS_WRITE)) {
                throw new IllegalArgumentException(
                    "Config file permissions are too broad; restrict to owner (e.g. chmod 600)");
            }
        } catch (UnsupportedOperationException ignored) {
            // Non-POSIX filesystem; skip POSIX permission check.
        } catch (IOException error) {
            throw new IllegalStateException("Could not inspect config file permissions", error);
        }
    }
}
