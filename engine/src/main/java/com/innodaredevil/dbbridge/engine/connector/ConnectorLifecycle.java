package com.innodaredevil.dbbridge.engine.connector;

import java.util.List;

public final class ConnectorLifecycle {
    private ConnectorLifecycle() {
    }

    /**
     * Bounds record count and provider-estimated serialized payload size per batch.
     */
    public record BatchLimit(int maxRecords, int maxBytes) {
        public BatchLimit {
            if (maxRecords <= 0) {
                throw new IllegalArgumentException("Maximum records must be positive");
            }
            if (maxBytes <= 0) {
                throw new IllegalArgumentException("Maximum bytes must be positive");
            }
        }
    }

    public interface BoundedReader<T> extends AutoCloseable {
        /**
         * Returns the next non-empty bounded batch, or an empty list only at end of input.
         * A record that cannot fit in maxBytes must fail explicitly rather than be skipped.
         */
        List<T> readBatch(BatchLimit limit);

        /** Cancels ongoing work and releases provider resources. */
        void cancel();

        @Override
        void close();
    }

    public interface BoundedWriter<T> extends AutoCloseable {
        /**
         * Writes one batch within the supplied limits. Oversized input must fail before
         * partially writing records; callers are responsible for splitting larger batches.
         */
        void write(List<T> records, BatchLimit limit);

        void flush();

        /** Cancels ongoing work and releases provider resources. */
        void cancel();

        @Override
        void close();
    }
}
