package com.innodaredevil.dbbridge.engine.connector;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public record ConnectorConfig(
    String connectorId,
    Map<String, String> options,
    SecretReference secret,
    Duration timeout
) {
    public ConnectorConfig {
        if (connectorId == null || connectorId.isBlank()) {
            throw new IllegalArgumentException("Connector id is required");
        }
        if (options == null) {
            throw new IllegalArgumentException("Connector options are required");
        }
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("Connector timeout must be positive");
        }
        LinkedHashMap<String, String> copied = new LinkedHashMap<>(options);
        for (Map.Entry<String, String> entry : copied.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                throw new IllegalArgumentException("Connector option name is required");
            }
            if (!entry.getKey().equals(entry.getKey().trim())) {
                throw new IllegalArgumentException("Connector option names must not be padded");
            }
            if (entry.getValue() == null) {
                throw new IllegalArgumentException(
                    "Connector option '" + entry.getKey() + "' has no value");
            }
            if (isSensitiveOption(entry.getKey())) {
                throw new IllegalArgumentException(
                    "Sensitive option '" + entry.getKey() + "' must use a secret reference");
            }
            if (containsSecretValue(entry.getValue())) {
                throw new IllegalArgumentException(
                    "Connector option '" + entry.getKey()
                        + "' must not contain embedded credentials");
            }
        }
        options = Map.copyOf(copied);
    }

    private static boolean isSensitiveOption(String name) {
        String normalized = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return normalized.contains("password")
            || normalized.contains("passwd")
            || normalized.contains("secret")
            || normalized.contains("token")
            || normalized.equals("pass")
            || normalized.equals("pwd")
            || normalized.contains("apikey")
            || normalized.contains("accesskey")
            || normalized.contains("privatekey")
            || normalized.contains("authorization")
            || normalized.contains("credential");
    }

    private static boolean containsSecretValue(String value) {
        if (value == null) {
            return false;
        }
        return value.matches("(?is).*([a-z][a-z0-9+.-]*://[^/@\\s]+@).*")
            || value.matches("(?is).*(?:[?&;]|\\b)(password|passwd|pwd|pass|secret|token"
                + "|authorization|api[_-]?key|access[_-]?key|private[_-]?key|client[_-]?secret)"
                + "\\s*=\\s*[^&;\\s]+.*");
    }

    public record SecretReference(String secretId) {
        public SecretReference {
            if (secretId == null || secretId.isBlank()) {
                throw new IllegalArgumentException("Secret reference id is required");
            }
            secretId = secretId.trim();
        }
    }

    public record ConfigSchema(List<ConfigField> fields) {
        public ConfigSchema {
            if (fields == null || fields.isEmpty()) {
                throw new IllegalArgumentException("Config schema fields are required");
            }
            java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
            for (ConfigField field : fields) {
                if (field == null) {
                    throw new IllegalArgumentException("Config schema fields cannot be null");
                }
                if (!names.add(field.name())) {
                    throw new IllegalArgumentException(
                        "Duplicate config field name: " + field.name());
                }
            }
            fields = List.copyOf(fields);
        }
    }

    public record ConfigField(
        String name,
        String label,
        FieldKind kind,
        boolean required,
        boolean secret
    ) {
        public ConfigField {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Config field name is required");
            }
            if (!name.equals(name.trim())) {
                throw new IllegalArgumentException("Config field names must not be padded");
            }
            if (label == null || label.isBlank()) {
                throw new IllegalArgumentException("Config field label is required");
            }
            if (kind == null) {
                throw new IllegalArgumentException("Config field kind is required");
            }
            if (secret && kind != FieldKind.STRING) {
                throw new IllegalArgumentException("Secret fields must be strings");
            }
            if (isSensitiveOption(name) && !secret) {
                throw new IllegalArgumentException(
                    "Sensitive config field '" + name + "' must be marked secret");
            }
        }
    }

    public enum FieldKind {
        STRING,
        INTEGER,
        BOOLEAN,
        URI,
        HOST
    }
}
