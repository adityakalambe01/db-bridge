package com.innodaredevil.dbbridge.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads and validates versioned CLI configuration files (schemaVersion = 1)
 * while enforcing file permission safety and rejecting inline secrets.
 */
public final class CliConfigLoader {
    public static final int SUPPORTED_SCHEMA_VERSION = 1;
    private static final long MAX_CONFIG_BYTES = 64 * 1024;
    private static final Pattern STRING_FIELD = Pattern.compile(
        "\"([A-Za-z0-9_]+)\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern INT_FIELD = Pattern.compile(
        "\"schemaVersion\"\\s*:\\s*(\\d+)");
    private static final Pattern FORBIDDEN_SECRET_KEY = Pattern.compile(
        "(?i)\"(password|passwd|secret|token|apikey|api_key)\"\\s*:");
    private static final Pattern URI_WITH_CREDENTIALS = Pattern.compile(
        "[a-zA-Z][a-zA-Z0-9+.-]*://[^/@\\s:]+:[^/@\\s]+@");

    public record CliConfig(
        int schemaVersion,
        String apiUrl,
        String connectorId,
        String secretRef,
        Map<String, String> rawFields
    ) {
    }

    private CliConfigLoader() {
    }

    public static CliConfig load(Path path) {
        CliSecretResolver.validateConfigFile(path);
        try {
            long size = Files.size(path);
            if (size > MAX_CONFIG_BYTES) {
                throw new IllegalArgumentException(
                    "Config file exceeds maximum allowed size of " + MAX_CONFIG_BYTES + " bytes");
            }
            return parse(Files.readString(path));
        } catch (IOException error) {
            throw new IllegalStateException("Could not read config file: " + error.getMessage(), error);
        }
    }

    public static CliConfig parse(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Config content must not be blank");
        }
        String trimmed = json.trim();
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            throw new IllegalArgumentException("Config file must be a JSON object");
        }
        if (FORBIDDEN_SECRET_KEY.matcher(trimmed).find()
            || URI_WITH_CREDENTIALS.matcher(trimmed).find()) {
            throw new IllegalArgumentException(
                "Config file must not contain inline credentials; use secretRef with env:VAR_NAME");
        }

        Matcher versionMatcher = INT_FIELD.matcher(trimmed);
        if (!versionMatcher.find()) {
            throw new IllegalArgumentException(
                "Missing required integer field 'schemaVersion' (expected "
                    + SUPPORTED_SCHEMA_VERSION + ")");
        }
        int version = Integer.parseInt(versionMatcher.group(1));
        if (version != SUPPORTED_SCHEMA_VERSION) {
            throw new IllegalArgumentException(
                "Unsupported config schemaVersion " + version
                    + "; supported version is " + SUPPORTED_SCHEMA_VERSION);
        }

        Map<String, String> fields = new LinkedHashMap<>();
        Matcher fieldMatcher = STRING_FIELD.matcher(trimmed);
        while (fieldMatcher.find()) {
            fields.put(fieldMatcher.group(1), fieldMatcher.group(2));
        }

        String secretRef = fields.get("secretRef");
        if (secretRef != null && !secretRef.isBlank() && !secretRef.startsWith("env:")) {
            throw new IllegalArgumentException(
                "Config field 'secretRef' must use env:VARIABLE_NAME syntax");
        }

        return new CliConfig(
            version,
            fields.get("apiUrl"),
            fields.get("connectorId"),
            secretRef,
            Map.copyOf(fields));
    }
}
