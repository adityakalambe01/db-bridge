package com.innodaredevil.dbbridge.engine.execution;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic verifier for checkpoint integrity, duplicate prevention,
 * recovery decisions, and throughput/latency budget checks.
 */
public final class CheckpointRecoveryVerifier {
    public enum RecoveryAction {
        RESUME_FROM_CHECKPOINT,
        RESTART_ENTITY,
        QUARANTINE_CORRUPT_CHECKPOINT
    }

    public record CheckpointObservation(
        String entityName,
        long lastCommittedRowCount,
        long sourceTotalRows,
        String lastCursorKey,
        boolean checksumValid
    ) {
    }

    public record ThroughputSample(
        long rowsProcessed,
        long durationMillis,
        double peakHeapUtilization
    ) {
    }

    public record BudgetCheckResult(
        boolean withinBudget,
        double rowsPerSecond,
        String reason
    ) {
    }

    private CheckpointRecoveryVerifier() {
    }

    public static RecoveryAction decideRecovery(
        String connectorFamily,
        CheckpointObservation checkpoint
    ) {
        if (checkpoint == null || !checkpoint.checksumValid()) {
            return RecoveryAction.QUARANTINE_CORRUPT_CHECKPOINT;
        }
        if (checkpoint.lastCommittedRowCount() < 0
            || (checkpoint.sourceTotalRows() >= 0
                && checkpoint.lastCommittedRowCount() > checkpoint.sourceTotalRows())) {
            return RecoveryAction.QUARANTINE_CORRUPT_CHECKPOINT;
        }
        if (!ReliabilityBudgets.supportsSafeResume(connectorFamily)) {
            return RecoveryAction.RESTART_ENTITY;
        }
        if (checkpoint.lastCursorKey() == null || checkpoint.lastCursorKey().isBlank()) {
            return RecoveryAction.RESTART_ENTITY;
        }
        return RecoveryAction.RESUME_FROM_CHECKPOINT;
    }

    public static Set<String> findDuplicateKeys(List<String> emittedKeys) {
        Set<String> seen = new HashSet<>();
        Set<String> duplicates = new HashSet<>();
        if (emittedKeys == null) {
            return duplicates;
        }
        for (String key : emittedKeys) {
            if (key != null && !seen.add(key)) {
                duplicates.add(key);
            }
        }
        return duplicates;
    }

    public static BudgetCheckResult evaluateThroughput(
        ThroughputSample sample,
        double minRowsPerSecond,
        ReliabilityBudgets.ExecutionBudget budget
    ) {
        if (sample == null || sample.durationMillis() <= 0 || sample.rowsProcessed() < 0) {
            return new BudgetCheckResult(false, 0.0, "Invalid throughput sample");
        }
        double rowsPerSecond = (sample.rowsProcessed() * 1000.0) / sample.durationMillis();
        if (!Double.isFinite(sample.peakHeapUtilization())
            || sample.peakHeapUtilization() < 0.0
            || sample.peakHeapUtilization() >= budget.heapPressureThreshold()) {
            return new BudgetCheckResult(
                false,
                rowsPerSecond,
                "Peak heap utilization invalid or exceeded budget threshold"
            );
        }
        if (rowsPerSecond < minRowsPerSecond) {
            return new BudgetCheckResult(
                false,
                rowsPerSecond,
                "Throughput fell below configured minimum rows/second"
            );
        }
        return new BudgetCheckResult(true, rowsPerSecond, "Within reliability budget");
    }
}
