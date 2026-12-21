package com.innodaredevil.dbbridge.engine.execution;

import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BoundedReader;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BoundedWriter;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.BatchOutcome;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.EntityMigrationResult;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.Status;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Executes a bounded, cancellable, checkpointed reader -> transform -> writer pipeline
 * for a single relational entity without loading the full dataset into memory.
 */
public final class StreamingTableExecutor {
    private final CheckpointStore checkpoints;

    public StreamingTableExecutor(CheckpointStore checkpoints) {
        this.checkpoints = checkpoints == null ? new CheckpointStore.InMemory() : checkpoints;
    }

    public EntityMigrationResult execute(
        String entityKey,
        BoundedReader<Map<String, Object>> reader,
        BoundedWriter<Map<String, Object>> writer,
        UnaryOperator<Map<String, Object>> transformer,
        MigrationRunOptions options,
        AtomicBoolean cancelled,
        Consumer<BatchOutcome> onBatch
    ) {
        if (entityKey == null || entityKey.isBlank()) {
            throw new IllegalArgumentException("entityKey is required");
        }
        if (reader == null) {
            throw new IllegalArgumentException("reader is required");
        }
        if (!options.dryRun() && writer == null) {
            throw new IllegalArgumentException("writer is required unless dryRun=true");
        }
        UnaryOperator<Map<String, Object>> transform = transformer == null ? row -> row : transformer;
        AtomicBoolean cancelFlag = cancelled == null ? new AtomicBoolean(false) : cancelled;

        long startNanos = System.nanoTime();
        Optional<ExecutionCheckpoint> existing = options.dryRun()
            ? Optional.empty()
            : checkpoints.load(entityKey);
        long processed = existing.map(ExecutionCheckpoint::processedRecords).orElse(0L);
        long committedBatches = existing.map(ExecutionCheckpoint::committedBatches).orElse(0L);
        long batchSequence = committedBatches;
        String lastKey = existing.map(ExecutionCheckpoint::lastKeyValue).orElse(null);
        long written = 0L;
        long skipped = 0L;
        List<String> warnings = new ArrayList<>();

        boolean resumeSkipping = !options.dryRun() && !options.keyColumns().isEmpty() && lastKey != null;

        try {
            while (true) {
                if (cancelFlag.get()) {
                    cancelQuietly(reader, writer);
                    return buildResult(entityKey, Status.CANCELLED, processed, written, skipped,
                        0L, committedBatches, lastKey, warnings, "Cancelled by caller", startNanos);
                }

                long batchStart = System.nanoTime();
                List<Map<String, Object>> rawBatch = reader.readBatch(options.batchLimit());
                if (rawBatch.isEmpty()) {
                    break;
                }

                List<Map<String, Object>> batchToWrite = new ArrayList<>(rawBatch.size());
                int batchSkipped = 0;
                for (Map<String, Object> row : rawBatch) {
                    if (resumeSkipping) {
                        String rowKey = extractKey(row, options.keyColumns());
                        batchSkipped++;
                        if (lastKey.equals(rowKey)) {
                            resumeSkipping = false;
                        }
                        continue;
                    }
                    batchToWrite.add(transform.apply(row));
                }

                skipped += batchSkipped;
                if (batchToWrite.isEmpty()) {
                    continue;
                }

                int batchWritten = 0;
                if (!options.dryRun()) {
                    writer.write(batchToWrite, options.batchLimit());
                    writer.flush();
                    batchWritten = batchToWrite.size();
                    committedBatches++;
                    lastKey = extractKey(batchToWrite.get(batchToWrite.size() - 1), options.keyColumns());
                    checkpoints.save(new ExecutionCheckpoint(
                        entityKey, processed + batchToWrite.size(), committedBatches, lastKey, Instant.now()));
                }

                processed += batchToWrite.size();
                written += batchWritten;
                batchSequence++;
                if (onBatch != null) {
                    long batchMillis = (System.nanoTime() - batchStart) / 1_000_000L;
                    onBatch.accept(new BatchOutcome(
                        batchSequence, rawBatch.size(), batchWritten, batchSkipped, 0, batchMillis));
                }
            }

            if (resumeSkipping) {
                return buildResult(entityKey, Status.FAILED, processed, written, skipped,
                    1L, committedBatches, lastKey, warnings,
                    "Resume checkpoint key was not found in source; aborting to avoid silent data loss",
                    startNanos);
            }

            Status status = options.dryRun() ? Status.DRY_RUN : Status.COMPLETED;
            return buildResult(entityKey, status, processed, written, skipped,
                0L, committedBatches, lastKey, warnings, null, startNanos);
        } catch (RuntimeException error) {
            cancelQuietly(reader, writer);
            return buildResult(entityKey, Status.FAILED, processed, written, skipped,
                1L, committedBatches, lastKey, warnings, error.getMessage(), startNanos);
        } finally {
            closeQuietly(reader);
            if (writer != null) {
                closeQuietly(writer);
            }
        }
    }

    static String extractKey(Map<String, Object> row, List<String> keyColumns) {
        if (keyColumns.isEmpty()) {
            return null;
        }
        StringBuilder encoded = new StringBuilder();
        for (String col : keyColumns) {
            Object value = row.get(col);
            if (value == null) {
                encoded.append("N;");
            } else {
                String text = String.valueOf(value);
                encoded.append('S').append(text.length()).append(':').append(text).append(';');
            }
        }
        return encoded.toString();
    }

    private static EntityMigrationResult buildResult(
        String entityKey,
        Status status,
        long processed,
        long written,
        long skipped,
        long failed,
        long committedBatches,
        String lastKey,
        List<String> warnings,
        String error,
        long startNanos
    ) {
        long durationMillis = (System.nanoTime() - startNanos) / 1_000_000L;
        return new EntityMigrationResult(
            entityKey, status, processed, written, skipped, failed,
            committedBatches, lastKey, warnings, error, durationMillis);
    }

    private static void cancelQuietly(BoundedReader<?> reader, BoundedWriter<?> writer) {
        try {
            reader.cancel();
        } catch (RuntimeException ignored) {
        }
        if (writer != null) {
            try {
                writer.cancel();
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static void closeQuietly(AutoCloseable resource) {
        try {
            resource.close();
        } catch (Exception ignored) {
        }
    }
}
