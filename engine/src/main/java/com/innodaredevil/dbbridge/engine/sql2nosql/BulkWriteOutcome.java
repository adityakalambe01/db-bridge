package com.innodaredevil.dbbridge.engine.sql2nosql;

import java.util.List;

/**
 * Item-level outcome summary for bounded document bulk writes.
 * Never masks partial failures as whole-batch success.
 */
public record BulkWriteOutcome(
    int attempted,
    int succeeded,
    int skipped,
    int failed,
    int retriable,
    List<ItemFailure> failures
) {
    public BulkWriteOutcome {
        if (attempted < 0 || succeeded < 0 || skipped < 0 || failed < 0 || retriable < 0) {
            throw new IllegalArgumentException("Bulk write counts must be non-negative");
        }
        failures = failures == null ? List.of() : List.copyOf(failures);
    }

    public record ItemFailure(
        int index,
        String targetId,
        int errorCode,
        boolean retriable,
        String reason
    ) {}

    public boolean fullySucceeded() {
        return failed == 0 && retriable == 0 && (succeeded + skipped) == attempted;
    }

    public boolean partiallySucceeded() {
        return succeeded > 0 && (failed > 0 || retriable > 0);
    }
}
