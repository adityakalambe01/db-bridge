package com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide;

import java.util.ArrayList;
import java.util.List;

/**
 * Enforces partition-aware wide-column scans, rejects evaluation-only stores,
 * and prevents silent stripping of Accumulo visibility labels.
 */
public final class WideColumnScanGuard {
    private WideColumnScanGuard() {}

    public record WideScanRequest(
        String profileId,
        boolean hasPartitionOrRowRange,
        boolean explicitFullScanOverride,
        int requestedBatch,
        boolean hasVisibilityLabels,
        boolean visibilityPolicySupplied
    ) {}

    public record WideScanResult(
        boolean allowed,
        List<String> errors,
        List<String> warnings
    ) {}

    public static WideScanResult evaluate(WideScanRequest request) {
        if (request == null || request.profileId() == null || request.profileId().isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        WideColumnProviderSemantics sem = Phase4WideColumnSemantics.findById(request.profileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 4 wide-column profile: " + request.profileId()));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (sem.evaluationOnly()) {
            errors.add(sem.displayName() + " is evaluation-only and not enabled as a database connector");
            return new WideScanResult(false, List.copyOf(errors), List.of());
        }
        if (request.requestedBatch() <= 0 || request.requestedBatch() > sem.maxScanBatch()) {
            errors.add("requestedBatch must be between 1 and " + sem.maxScanBatch());
        }
        if (!request.hasPartitionOrRowRange() && !request.explicitFullScanOverride()) {
            errors.add("Unrestricted full scan rejected by default; supply partition/row range or explicit override");
        } else if (!request.hasPartitionOrRowRange()) {
            warnings.add("Operator explicitly overrode partition-aware scan guard");
        }
        if (request.hasVisibilityLabels() && !request.visibilityPolicySupplied()) {
            errors.add("Cell visibility labels detected; explicit visibilityPolicy is required");
        }

        return new WideScanResult(errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings));
    }
}
