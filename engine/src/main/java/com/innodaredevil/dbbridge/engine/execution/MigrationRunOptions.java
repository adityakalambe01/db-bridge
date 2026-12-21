package com.innodaredevil.dbbridge.engine.execution;

import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BatchLimit;
import java.util.List;

/**
 * Bounded execution limits and conflict/dry-run policies for a table migration.
 */
public record MigrationRunOptions(
    BatchLimit batchLimit,
    ConflictPolicy conflictPolicy,
    boolean dryRun,
    int maxInFlightBatches,
    List<String> keyColumns
) {
    public MigrationRunOptions {
        if (batchLimit == null) {
            throw new IllegalArgumentException("batchLimit is required");
        }
        conflictPolicy = conflictPolicy == null ? ConflictPolicy.FAIL : conflictPolicy;
        if (maxInFlightBatches < 1 || maxInFlightBatches > 64) {
            throw new IllegalArgumentException("maxInFlightBatches must be between 1 and 64");
        }
        keyColumns = keyColumns == null ? List.of() : List.copyOf(keyColumns);
    }

    public static MigrationRunOptions defaults(int maxRecords, int maxBytes) {
        return new MigrationRunOptions(
            new BatchLimit(maxRecords, maxBytes),
            ConflictPolicy.FAIL,
            false,
            1,
            List.of());
    }
}
