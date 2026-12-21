package com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Validates Phase 6 time-series transfer requests to protect timestamp precision,
 * series tags, retention/downsampling policies, and remote-write-only boundaries.
 */
public final class TimeSeriesTransferValidator {
    private TimeSeriesTransferValidator() {}

    public record TimeSeriesTransferRequest(
        String sourceProfileId,
        String targetProfileId,
        boolean hasTimeWindowBound,
        int requestedBatch,
        boolean precisionPolicyConfirmed,
        boolean retentionPolicyConfirmed
    ) {}

    public record TimeSeriesTransferResult(
        boolean allowed,
        List<String> errors,
        List<String> warnings
    ) {}

    public static TimeSeriesTransferResult validate(TimeSeriesTransferRequest request) {
        if (request == null || request.sourceProfileId() == null || request.sourceProfileId().isBlank()
            || request.targetProfileId() == null || request.targetProfileId().isBlank()) {
            throw new IllegalArgumentException("sourceProfileId and targetProfileId are required");
        }
        TimeSeriesProviderSemantics source = Phase6TimeSeriesSemantics.findById(request.sourceProfileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 6 time-series profile: " + request.sourceProfileId()));
        TimeSeriesProviderSemantics target = Phase6TimeSeriesSemantics.findById(request.targetProfileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 6 time-series profile: " + request.targetProfileId()));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (source.remoteWriteOnly()) {
            errors.add("Source " + source.displayName()
                + " is remote-write-only and cannot be used as a general CRUD/migration source");
        }
        if (!request.hasTimeWindowBound()) {
            errors.add("Time-window range bound is required (" + source.paginationModel() + ")");
        }
        if (request.requestedBatch() <= 0 || request.requestedBatch() > source.maxWindowBatch()) {
            errors.add("requestedBatch must be between 1 and " + source.maxWindowBatch());
        }
        Set<String> sourcePrecisions = parsePrecisions(source.timestampPrecision());
        Set<String> targetPrecisions = parsePrecisions(target.timestampPrecision());
        boolean precisionCompatible = targetPrecisions.containsAll(sourcePrecisions);
        if (!precisionCompatible && !request.precisionPolicyConfirmed()) {
            errors.add("Timestamp precision mismatch (" + source.timestampPrecision()
                + " -> " + target.timestampPrecision() + "); explicit precisionPolicyConfirmed required");
        }
        if (!request.retentionPolicyConfirmed()) {
            errors.add("Explicit retentionPolicyConfirmed is required for time-series migration");
        }
        if (target.remoteWriteOnly()) {
            warnings.add("Target " + target.displayName() + " accepts remote-write ingestion only");
        }

        return new TimeSeriesTransferResult(errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings));
    }

    private static Set<String> parsePrecisions(String description) {
        String lower = description == null ? "" : description.toLowerCase(Locale.ROOT);
        enum Unit { SECOND, MILLISECOND, MICROSECOND, NANOSECOND }
        EnumSet<Unit> units = EnumSet.noneOf(Unit.class);
        if (lower.contains("nanosecond") || lower.contains("(ns)")) units.add(Unit.NANOSECOND);
        if (lower.contains("microsecond") || lower.contains("(us)")) units.add(Unit.MICROSECOND);
        if (lower.contains("millisecond") || lower.contains("(ms)")) units.add(Unit.MILLISECOND);
        if (lower.contains("second") && units.isEmpty()) units.add(Unit.SECOND);
        Set<String> result = new java.util.HashSet<>();
        for (Unit u : units) result.add(u.name());
        return result;
    }
}
