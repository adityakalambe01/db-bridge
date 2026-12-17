package com.innodaredevil.dbbridge.engine.connector;

public record ConnectorMetadata(
    String id,
    String displayName,
    ConnectorFamily family,
    String driverName,
    String minimumDriverVersion,
    String providerVersion,
    ConnectorConfig.ConfigSchema configSchema,
    ConnectorCapabilities capabilities
) {
    public ConnectorMetadata {
        requireText(id, "Connector id");
        requireText(displayName, "Display name");
        requireText(driverName, "Driver name");
        requireText(minimumDriverVersion, "Minimum driver version");
        requireText(providerVersion, "Provider version");
        if (!id.matches("[a-z0-9][a-z0-9._-]{0,63}")) {
            throw new IllegalArgumentException("Invalid connector id: " + id);
        }
        if (family == null) {
            throw new IllegalArgumentException("Connector family is required");
        }
        if (configSchema == null) {
            throw new IllegalArgumentException("Connector config schema is required");
        }
        if (capabilities == null) {
            throw new IllegalArgumentException("Connector capabilities are required");
        }
    }

    private static void requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
    }
}
