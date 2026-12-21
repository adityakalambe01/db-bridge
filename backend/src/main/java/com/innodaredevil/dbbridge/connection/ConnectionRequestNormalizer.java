package com.innodaredevil.dbbridge.connection;

import com.innodaredevil.dbbridge.engine.connector.ConnectionConfigNormalizer;
import com.innodaredevil.dbbridge.engine.connector.ConnectionSecretRedactor;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class ConnectionRequestNormalizer {
    private ConnectionRequestNormalizer() {
    }

    static ConnectorConfig normalize(ConnectionDtos.WriteRequest request) {
        int timeoutSeconds = request.timeoutSeconds() == null
            ? 10 : request.timeoutSeconds();
        if (timeoutSeconds < 1 || timeoutSeconds > 300) {
            throw new IllegalArgumentException(
                "Connect timeout must be between 1 and 300 seconds");
        }
        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        if (request.uri() != null && !request.uri().isBlank()) {
            return ConnectionConfigNormalizer.fromUri(
                request.uri(), request.secretReference(), timeout);
        }
        if (request.connectorId() == null || request.connectorId().isBlank()) {
            throw new IllegalArgumentException("Connector id is required");
        }
        Map<String, String> options = request.options() == null
            ? Map.of() : new LinkedHashMap<>(request.options());
        options.forEach((name, value) -> {
            if (ConnectionSecretRedactor.isSensitive(name)) {
                throw new IllegalArgumentException(
                    "Sensitive options must use a secret reference");
            }
        });
        String connectorId = request.connectorId().trim()
            .toLowerCase(Locale.ROOT);
        ConnectorRegistry.load().findById(connectorId).orElseThrow(
            () -> new IllegalArgumentException("Unknown connector: " + connectorId));
        if (!"sqlite".equals(connectorId) && !"dynamodb".equals(connectorId)) {
            if ("cassandra".equals(connectorId)) {
                String raw = options.getOrDefault("contactPoints", options.get("host"));
                if (raw == null || raw.isBlank()) {
                    throw new IllegalArgumentException("Cassandra contactPoints is required");
                }
                for (String cp : raw.split(",")) {
                    ConnectionConfigNormalizer.validateHost(connectorId, cp.trim());
                }
            } else if ("couchbase".equals(connectorId)) {
                String connStr = options.get("connectionString");
                if (connStr == null || connStr.isBlank()) {
                    throw new IllegalArgumentException("Couchbase connectionString is required");
                }
            } else {
                ConnectionConfigNormalizer.validateHost(
                    connectorId, options.get("host"));
            }
        }
        return new ConnectorConfig(
            connectorId,
            Map.copyOf(options),
            request.secretReference() == null ? null
                : new ConnectorConfig.SecretReference(request.secretReference().trim()),
            timeout);
    }
}
