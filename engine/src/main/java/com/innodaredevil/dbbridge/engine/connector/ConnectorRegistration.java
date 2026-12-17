package com.innodaredevil.dbbridge.engine.connector;

import java.util.Set;

public record ConnectorRegistration(
    Connector connector,
    ConnectorMetadata metadata,
    Set<ConnectorCapability> implementedCapabilities
) {
    public ConnectorRegistration {
        if (connector == null) {
            throw new IllegalArgumentException("Connector implementation is required");
        }
        if (metadata == null) {
            throw new IllegalArgumentException("Connector metadata is required");
        }
        if (implementedCapabilities == null
            || implementedCapabilities.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("Implemented capabilities are required");
        }
        implementedCapabilities = Set.copyOf(implementedCapabilities);
    }
}
