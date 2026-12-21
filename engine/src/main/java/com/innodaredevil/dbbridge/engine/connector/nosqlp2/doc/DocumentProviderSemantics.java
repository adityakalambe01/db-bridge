package com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc;

import java.util.List;

/**
 * Native document-provider semantics for NoSQL Phase 2.
 * API compatibility (e.g. MongoDB wire protocol) never proves semantic equivalence.
 */
public record DocumentProviderSemantics(
    String profileId,
    String displayName,
    String idField,
    String revisionField,
    String nestingPolicy,
    String attachmentPolicy,
    String indexPolicy,
    String validatorPolicy,
    String consistencyModel,
    String bulkErrorSemantics,
    long maxDocumentBytes,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment,
    int defaultPort,
    List<String> requiredConnectionSettings
) {
    public DocumentProviderSemantics {
        if (profileId == null || profileId.isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        if (maxDocumentBytes <= 0) {
            throw new IllegalArgumentException("maxDocumentBytes must be positive for " + profileId);
        }
        requiredConnectionSettings = requiredConnectionSettings == null
            ? List.of() : List.copyOf(requiredConnectionSettings);
    }
}
