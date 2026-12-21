package com.innodaredevil.dbbridge.migration;

import java.time.Instant;
import java.util.UUID;

/**
 * Request and response DTOs for migration definitions, job history, events, and timing/ETA.
 */
public final class MigrationDtos {
    private MigrationDtos() {
    }

    public record CreateDefinitionRequest(
        String displayName,
        UUID sourceProfileId,
        UUID targetProfileId,
        UUID sourceSnapshotId,
        UUID targetSnapshotId,
        Integer mappingRevision,
        String configJson
    ) {
    }

    public record DefinitionResponse(
        UUID id,
        String displayName,
        UUID sourceProfileId,
        UUID targetProfileId,
        UUID sourceSnapshotId,
        UUID targetSnapshotId,
        int mappingRevision,
        String configJson,
        Instant createdAt,
        Instant updatedAt
    ) {
    }

    public record CreateJobRequest(
        UUID definitionId,
        Boolean dryRun,
        Long totalRecords
    ) {
    }

    public record JobResponse(
        UUID id,
        UUID definitionId,
        MigrationJobStatus status,
        boolean dryRun,
        int mappingRevision,
        UUID sourceProfileId,
        UUID targetProfileId,
        UUID sourceSnapshotId,
        UUID targetSnapshotId,
        Long totalRecords,
        long processedRecords,
        long succeededRecords,
        long skippedRecords,
        long failedRecords,
        String validationStatus,
        String errorCode,
        String errorMessage,
        Instant createdAt,
        Instant queuedAt,
        Instant startedAt,
        Instant validationStartedAt,
        Instant completedAt,
        Long durationMillis
    ) {
    }

    public record ProgressUpdateRequest(
        Long totalRecords,
        long processedRecords,
        long succeededRecords,
        long skippedRecords,
        long failedRecords,
        Long recentRecordsPerSecond
    ) {
    }

    public record EventResponse(
        UUID id,
        UUID jobId,
        String eventType,
        String fromStatus,
        String toStatus,
        String errorCode,
        String message,
        Instant occurredAt
    ) {
    }

    public record TimingResponse(
        UUID jobId,
        MigrationJobStatus status,
        long elapsedMillis,
        Double recordsPerSecond,
        boolean etaAvailable,
        Long estimatedRemainingMillis,
        String confidence,
        String unavailableReason
    ) {
    }
}
