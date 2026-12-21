package com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv;

import java.util.List;

/**
 * Native key-value provider semantics for NoSQL Phase 2.
 * Always requires bounded cursor/range scans and explicit key-collision,
 * binary-payload, serialization, and partial-write policies.
 */
public record KeyValueProviderSemantics(
    String profileId,
    String displayName,
    String namespaceModel,
    String keyEncoding,
    String valueEncoding,
    String ttlBehavior,
    String consistencyModel,
    String persistenceModel,
    String scanMode,
    int maxScanBatchSize,
    String collisionPolicy,
    String binaryPayloadPolicy,
    String serializationPolicy,
    String partialWritePolicy,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment,
    int defaultPort,
    List<String> requiredConnectionSettings
) {
    public KeyValueProviderSemantics {
        if (profileId == null || profileId.isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        if (maxScanBatchSize <= 0) {
            throw new IllegalArgumentException("maxScanBatchSize must be positive for " + profileId);
        }
        requiredConnectionSettings = requiredConnectionSettings == null
            ? List.of() : List.copyOf(requiredConnectionSettings);
    }
}
