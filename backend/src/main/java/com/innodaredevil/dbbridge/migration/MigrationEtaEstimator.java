package com.innodaredevil.dbbridge.migration;

import java.time.Duration;
import java.time.Instant;

/**
 * Computes elapsed time, throughput, and informational ETA strictly from
 * observed persisted progress. Never fabricates an estimate when total is
 * unknown, progress is zero, stalled, or the job has terminated.
 */
public final class MigrationEtaEstimator {
    private static final double MIN_ELAPSED_SECONDS = 0.5;
    private static final long MIN_SAMPLE_RECORDS = 10;

    private MigrationEtaEstimator() {
    }

    public static TimingSnapshot estimate(
        MigrationJobStatus status,
        Instant startedAt,
        Instant completedAt,
        Instant now,
        Long totalRecords,
        long processedRecords,
        Long recentRecordsPerSecond
    ) {
        if (startedAt == null) {
            return new TimingSnapshot(
                0L, null, false, null, "UNAVAILABLE", "Job has not started yet");
        }
        Instant effectiveEnd = (completedAt != null) ? completedAt : (now != null ? now : Instant.now());
        long elapsedMillis = Math.max(0L, Duration.between(startedAt, effectiveEnd).toMillis());
        double elapsedSeconds = elapsedMillis / 1000.0;

        Double observedRate = (elapsedSeconds > 0 && processedRecords > 0)
            ? processedRecords / elapsedSeconds
            : null;
        Double effectiveRate = resolveRate(observedRate, recentRecordsPerSecond);

        if (status != null && status.isTerminal()) {
            return new TimingSnapshot(
                elapsedMillis, effectiveRate, false, 0L, "COMPLETE", "Job has reached terminal state");
        }
        if (totalRecords == null) {
            return new TimingSnapshot(
                elapsedMillis, effectiveRate, false, null, "UNAVAILABLE", "Total record count is unknown");
        }
        if (processedRecords >= totalRecords) {
            return new TimingSnapshot(
                elapsedMillis, effectiveRate, true, 0L, "HIGH", "All known records processed");
        }
        if (processedRecords < MIN_SAMPLE_RECORDS || elapsedSeconds < MIN_ELAPSED_SECONDS) {
            return new TimingSnapshot(
                elapsedMillis, effectiveRate, false, null, "LOW", "Insufficient progress sample");
        }
        if (effectiveRate == null || effectiveRate <= 0.0) {
            return new TimingSnapshot(
                elapsedMillis, null, false, null, "UNAVAILABLE", "No active throughput observed");
        }

        long remainingRecords = totalRecords - processedRecords;
        long etaMillis = Math.round((remainingRecords / effectiveRate) * 1000.0);
        String confidence = (processedRecords >= totalRecords / 5 || elapsedSeconds >= 10.0)
            ? "MEDIUM"
            : "LOW";
        return new TimingSnapshot(elapsedMillis, effectiveRate, true, etaMillis, confidence, null);
    }

    private static Double resolveRate(Double observedRate, Long recentRecordsPerSecond) {
        if (recentRecordsPerSecond != null) {
            if (recentRecordsPerSecond <= 0L) {
                return null;
            }
            if (observedRate == null) {
                return recentRecordsPerSecond.doubleValue();
            }
            // Weighted smoothing favoring recent throughput while retaining stability
            return (0.7 * recentRecordsPerSecond) + (0.3 * observedRate);
        }
        return observedRate;
    }

    public record TimingSnapshot(
        long elapsedMillis,
        Double recordsPerSecond,
        boolean etaAvailable,
        Long estimatedRemainingMillis,
        String confidence,
        String unavailableReason
    ) {
    }
}
