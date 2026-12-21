package com.innodaredevil.dbbridge.engine.execution;

import java.time.Instant;

/**
 * Per-entity restart checkpoint persisted immediately after target commit.
 */
public record ExecutionCheckpoint(
    String entityKey,
    long processedRecords,
    long committedBatches,
    String lastKeyValue,
    Instant committedAtUtc
) {
    public ExecutionCheckpoint {
        if (entityKey == null || entityKey.isBlank()) {
            throw new IllegalArgumentException("Checkpoint entityKey is required");
        }
        if (processedRecords < 0 || committedBatches < 0) {
            throw new IllegalArgumentException("Checkpoint counts cannot be negative");
        }
        if (committedAtUtc == null) {
            throw new IllegalArgumentException("Checkpoint committedAtUtc is required");
        }
    }
}
