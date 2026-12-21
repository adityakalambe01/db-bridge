package com.innodaredevil.dbbridge.engine.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BatchLimit;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BoundedReader;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BoundedWriter;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.EntityMigrationResult;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.Status;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class StreamingTableExecutorTest {
    @Test
    void dryRunReadsAllRowsWithoutWritingOrCheckpointing() {
        CheckpointStore store = new CheckpointStore.InMemory();
        StreamingTableExecutor executor = new StreamingTableExecutor(store);
        List<Map<String, Object>> rows = sampleRows(5);
        ListReader reader = new ListReader(rows);
        MigrationRunOptions options = new MigrationRunOptions(
            new BatchLimit(2, 4096), ConflictPolicy.FAIL, true, 1, List.of("id"));

        EntityMigrationResult result = executor.execute(
            "public.items", reader, null, row -> row, options, new AtomicBoolean(false), null);

        assertEquals(Status.DRY_RUN, result.status());
        assertEquals(5, result.processedRecords());
        assertEquals(0, result.writtenRecords());
        assertTrue(reader.closed);
        assertTrue(store.load("public.items").isEmpty());
    }

    @Test
    void resumesSafelyAfterFailureWithoutDuplicatesOrMissingRecords() {
        CheckpointStore store = new CheckpointStore.InMemory();
        StreamingTableExecutor executor = new StreamingTableExecutor(store);
        List<Map<String, Object>> rows = sampleRows(5);
        ListWriter writer = new ListWriter(2);
        MigrationRunOptions options = new MigrationRunOptions(
            new BatchLimit(2, 4096), ConflictPolicy.FAIL, false, 1, List.of("id"));

        EntityMigrationResult failed = executor.execute(
            "public.items", new ListReader(rows), writer, row -> row, options,
            new AtomicBoolean(false), null);

        assertEquals(Status.FAILED, failed.status());
        assertEquals(2, writer.committed.size());
        assertEquals("S1:2;", store.load("public.items").orElseThrow().lastKeyValue());

        writer.failOnBatch = -1;
        EntityMigrationResult resumed = executor.execute(
            "public.items", new ListReader(rows), writer, row -> row, options,
            new AtomicBoolean(false), null);

        assertEquals(Status.COMPLETED, resumed.status());
        assertEquals(5, writer.committed.size());
        List<Object> ids = writer.committed.stream().map(r -> r.get("id")).toList();
        assertEquals(List.of(1, 2, 3, 4, 5), ids);
    }

    @Test
    void stopsAndReleasesResourcesWhenCancelled() {
        CheckpointStore store = new CheckpointStore.InMemory();
        StreamingTableExecutor executor = new StreamingTableExecutor(store);
        ListReader reader = new ListReader(sampleRows(10));
        ListWriter writer = new ListWriter(-1);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        MigrationRunOptions options = new MigrationRunOptions(
            new BatchLimit(2, 4096), ConflictPolicy.FAIL, false, 1, List.of("id"));

        EntityMigrationResult result = executor.execute(
            "public.items", reader, writer, row -> row, options, cancelled,
            batch -> {
                if (batch.batchIndex() == 1) {
                    cancelled.set(true);
                }
            });

        assertEquals(Status.CANCELLED, result.status());
        assertEquals(2, result.writtenRecords());
        assertTrue(reader.closed);
        assertTrue(writer.closed);
    }

    @Test
    void encodesCompositeKeysWithoutDelimiterCollisions() {
        String first = StreamingTableExecutor.extractKey(
            Map.of("a", "x|y", "b", "z"), List.of("a", "b"));
        String second = StreamingTableExecutor.extractKey(
            Map.of("a", "x", "b", "y|z"), List.of("a", "b"));
        assertTrue(!first.equals(second));

        Map<String, Object> withNull = new java.util.HashMap<>();
        withNull.put("a", null);
        String nullKey = StreamingTableExecutor.extractKey(withNull, List.of("a"));
        String literalNullKey = StreamingTableExecutor.extractKey(Map.of("a", "null"), List.of("a"));
        assertTrue(!nullKey.equals(literalNullKey));
    }

    @Test
    void failsExplicitlyWhenCheckpointKeyIsMissingFromSource() {
        CheckpointStore store = new CheckpointStore.InMemory();
        store.save(new ExecutionCheckpoint(
            "public.items", 2, 1, "S3:999;", java.time.Instant.now()));
        StreamingTableExecutor executor = new StreamingTableExecutor(store);
        MigrationRunOptions options = new MigrationRunOptions(
            new BatchLimit(2, 4096), ConflictPolicy.FAIL, false, 1, List.of("id"));

        EntityMigrationResult result = executor.execute(
            "public.items", new ListReader(sampleRows(3)), new ListWriter(-1),
            row -> row, options, new AtomicBoolean(false), null);

        assertEquals(Status.FAILED, result.status());
        assertTrue(result.errorMessage().contains("checkpoint key was not found"));
    }

    @Test
    void dryRunIgnoresExistingCheckpointAndIncrementsBatchSequence() {
        CheckpointStore store = new CheckpointStore.InMemory();
        store.save(new ExecutionCheckpoint(
            "public.items", 2, 1, "S1:2;", java.time.Instant.now()));
        StreamingTableExecutor executor = new StreamingTableExecutor(store);
        List<Long> seenBatches = new ArrayList<>();
        MigrationRunOptions options = new MigrationRunOptions(
            new BatchLimit(2, 4096), ConflictPolicy.FAIL, true, 1, List.of("id"));

        EntityMigrationResult result = executor.execute(
            "public.items", new ListReader(sampleRows(5)), null, row -> row,
            options, new AtomicBoolean(false), batch -> seenBatches.add(batch.batchIndex()));

        assertEquals(Status.DRY_RUN, result.status());
        assertEquals(5, result.processedRecords());
        assertEquals(List.of(1L, 2L, 3L), seenBatches);
    }

    private static List<Map<String, Object>> sampleRows(int count) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            rows.add(Map.of("id", i, "name", "item-" + i));
        }
        return rows;
    }

    private static final class ListReader implements BoundedReader<Map<String, Object>> {
        private final List<Map<String, Object>> data;
        private int cursor;
        boolean closed;

        ListReader(List<Map<String, Object>> data) {
            this.data = data;
        }

        @Override
        public List<Map<String, Object>> readBatch(BatchLimit limit) {
            if (cursor >= data.size()) return List.of();
            int end = Math.min(data.size(), cursor + limit.maxRecords());
            List<Map<String, Object>> slice = List.copyOf(data.subList(cursor, end));
            cursor = end;
            return slice;
        }

        @Override
        public void cancel() {
            close();
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private static final class ListWriter implements BoundedWriter<Map<String, Object>> {
        final List<Map<String, Object>> committed = new ArrayList<>();
        final List<Map<String, Object>> staged = new ArrayList<>();
        int failOnBatch;
        int batchesSeen;
        boolean closed;

        ListWriter(int failOnBatch) {
            this.failOnBatch = failOnBatch;
        }

        @Override
        public void write(List<Map<String, Object>> records, BatchLimit limit) {
            batchesSeen++;
            if (batchesSeen == failOnBatch) {
                throw new RuntimeException("Simulated transient write error");
            }
            staged.addAll(records);
        }

        @Override
        public void flush() {
            committed.addAll(staged);
            staged.clear();
        }

        @Override
        public void cancel() {
            staged.clear();
            close();
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
