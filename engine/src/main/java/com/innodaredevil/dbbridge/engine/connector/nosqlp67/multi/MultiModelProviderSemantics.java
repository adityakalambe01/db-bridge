package com.innodaredevil.dbbridge.engine.connector.nosqlp67.multi;

import java.util.List;

/**
 * Native multi-model/emerging database semantics for NoSQL Phase 7.
 * Each product keeps explicit distinct model capabilities rather than
 * product-name deduplication.
 */
public record MultiModelProviderSemantics(
    String profileId,
    String displayName,
    String selectedApiProfile,
    List<String> supportedModels,
    String identityModel,
    String consistencyModel,
    String transactionModel,
    String checkpointModel,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment
) {
    public MultiModelProviderSemantics {
        supportedModels = supportedModels == null ? List.of() : List.copyOf(supportedModels);
    }
}
