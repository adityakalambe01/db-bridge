package com.innodaredevil.dbbridge.engine.execution;

import java.util.List;

/**
 * Result summaries for individual batches and full entity migrations.
 */
public final class BatchExecutionResult {
    private BatchExecutionResult() {
    }

    public enum Status {
        COMPLETED,
        DRY_RUN,
        CANCELLED,
        FAILED
    }

    public record BatchOutcome(
        long batchIndex,
        int readCount,
        int writtenCount,
        int skippedCount,
        int failedCount,
        long durationMillis
    ) {
    }

    public record EntityMigrationResult(
        String entityKey,
        Status status,
        long processedRecords,
        long writtenRecords,
        long skippedRecords,
        long failedRecords,
        long committedBatches,
        String lastKeyValue,
        List<String> warnings,
        String errorMessage,
        long durationMillis
    ) {
        public EntityMigrationResult {
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
        }
    }
}
