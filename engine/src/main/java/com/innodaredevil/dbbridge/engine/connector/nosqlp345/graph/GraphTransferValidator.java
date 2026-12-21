package com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates graph transfer requests against Phase 3 traversal, identity,
 * edge-direction, multi-edge, and dangling-reference rules.
 */
public final class GraphTransferValidator {
    private GraphTransferValidator() {}

    public enum DanglingEdgePolicy {
        REJECT,
        QUARANTINE,
        CREATE_STUB_VERTEX
    }

    public record GraphTransferRequest(
        String profileId,
        int requestedBatchSize,
        boolean hasDuplicateVertexIds,
        boolean hasDanglingEdges,
        DanglingEdgePolicy danglingEdgePolicy,
        boolean directionPreserved,
        boolean multiEdgeInput
    ) {}

    public record GraphTransferValidationResult(
        boolean allowed,
        List<String> errors,
        List<String> warnings
    ) {}

    public static GraphTransferValidationResult validate(GraphTransferRequest request) {
        if (request == null || request.profileId() == null || request.profileId().isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        GraphProviderSemantics sem = Phase3GraphSemantics.findById(request.profileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 3 graph profile: " + request.profileId()));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (request.requestedBatchSize() <= 0 || request.requestedBatchSize() > sem.maxTraversalBatch()) {
            errors.add("requestedBatchSize must be between 1 and " + sem.maxTraversalBatch());
        }
        if (request.hasDuplicateVertexIds()) {
            errors.add("Duplicate vertex IDs detected; remap using stable external key (" + sem.vertexIdModel() + ")");
        }
        if (request.hasDanglingEdges() && request.danglingEdgePolicy() == null) {
            errors.add("Dangling edges detected; explicit danglingEdgePolicy is required");
        } else if (request.hasDanglingEdges() && request.danglingEdgePolicy() == DanglingEdgePolicy.QUARANTINE) {
            warnings.add("Dangling edges will be quarantined for operator review");
        }
        if (!request.directionPreserved()) {
            errors.add("Edge direction must be preserved (" + sem.directionModel() + ")");
        }
        if (request.multiEdgeInput() && !sem.supportsMultiEdge()) {
            errors.add(sem.displayName() + " does not natively support multi-edges between the same endpoints");
        }

        return new GraphTransferValidationResult(
            errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings));
    }
}
