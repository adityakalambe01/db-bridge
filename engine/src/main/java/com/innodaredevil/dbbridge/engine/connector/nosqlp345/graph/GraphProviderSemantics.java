package com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph;

/**
 * Native graph-provider semantics for NoSQL Phase 3.
 * Preserves vertex/edge identity, labels/types, direction, multi-edge behavior,
 * and dangling-reference policies.
 */
public record GraphProviderSemantics(
    String profileId,
    String displayName,
    String vertexIdModel,
    String edgeIdModel,
    String labelModel,
    String directionModel,
    boolean supportsMultiEdge,
    String danglingRefPolicy,
    int maxTraversalBatch,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment
) {
    public GraphProviderSemantics {
        if (profileId == null || profileId.isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        if (maxTraversalBatch <= 0) {
            throw new IllegalArgumentException("maxTraversalBatch must be positive for " + profileId);
        }
    }
}
