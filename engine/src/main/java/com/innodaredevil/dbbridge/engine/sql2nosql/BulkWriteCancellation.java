package com.innodaredevil.dbbridge.engine.sql2nosql;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cooperative cancellation flag and commit-only checkpoint callback for bounded
 * SQL-to-document execution.
 */
public final class BulkWriteCancellation {
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public void cancel() {
        cancelled.set(true);
    }

    public boolean isCancelled() {
        return cancelled.get();
    }

    @FunctionalInterface
    public interface CheckpointCallback {
        void onBatchCommitted(String collection, long cumulativeSucceeded, Object lastCommittedId);
    }
}
