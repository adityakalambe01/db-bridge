package com.innodaredevil.dbbridge.engine.connector;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import org.junit.jupiter.api.Test;

public abstract class ConnectorProviderContractTest<TDiscovery, TRecord> {
    protected abstract Connector connector();

    protected abstract ConnectorConfig validConfig();

    protected abstract ConnectorConfig invalidConfig();

    protected abstract ConnectorLifecycle.BatchLimit batchLimit();

    protected abstract void testConnection(ConnectorConfig config);

    protected abstract TDiscovery discover(ConnectorConfig config);

    protected abstract ConnectorLifecycle.BoundedReader<TRecord> openReader(
        ConnectorConfig config
    );

    protected abstract ConnectorLifecycle.BoundedReader<TRecord> openFailingReader(
        ConnectorConfig config
    );

    protected abstract ConnectorLifecycle.BoundedReader<TRecord> openOversizedRecordReader(
        ConnectorConfig config
    );

    protected abstract ConnectorLifecycle.BoundedWriter<TRecord> openWriter(
        ConnectorConfig config
    );

    protected abstract ConnectorLifecycle.BoundedWriter<TRecord> openFailingWriter(
        ConnectorConfig config
    );

    protected abstract List<TRecord> sampleWriteBatch();

    protected abstract List<TRecord> expectedReadRecords();

    protected abstract List<TRecord> oversizedWriteBatch(
        ConnectorLifecycle.BatchLimit limit
    );

    protected abstract ToIntFunction<TRecord> serializedSize();

    protected abstract void assertWrittenBatch(List<TRecord> expected);

    protected abstract void assertNoPartialWrite();

    protected abstract void assertReaderReleased();

    protected abstract void assertWriterReleased();

    protected abstract void invokeFailureScenario();

    protected boolean orderedReads() { return true; }

    @Test
    void registersMetadataAndCapabilitiesConsistently() {
        ConnectorRegistry registry = ConnectorRegistry.of(List.of(connector()));
        ConnectorRegistration registration = registry
            .findById(connector().metadata().id())
            .orElseThrow();

        assertEquals(connector().metadata(), registration.metadata());
        assertEquals(registration.implementedCapabilities(),
            connector().implementedCapabilities());
    }

    @Test
    void testsConnectionAndDiscoversWhenAdvertised() {
        ConnectorMetadata metadata = connector().metadata();
        if (metadata.capabilities().connectionTest()) {
            assertDoesNotThrow(() -> testConnection(validConfig()));
            ConnectorException invalid = assertThrows(
                ConnectorException.class,
                () -> testConnection(invalidConfig()));
            assertNotEquals(ConnectorException.ErrorCategory.UNKNOWN, invalid.category());
        }
        if (metadata.capabilities().discovery()) {
            assertNotNull(discover(validConfig()));
        }
    }

    @Test
    void readsAndWritesWithinDeclaredBatchLimits() {
        ConnectorMetadata metadata = connector().metadata();
        ConnectorLifecycle.BatchLimit limit = batchLimit();
        if (metadata.capabilities().boundedRead()) {
            List<TRecord> expected = new ArrayList<>(expectedReadRecords());
            List<TRecord> actual = new ArrayList<>();
            try (ConnectorLifecycle.BoundedReader<TRecord> reader =
                    openReader(validConfig())) {
                List<TRecord> batch;
                while (!(batch = reader.readBatch(limit)).isEmpty()) {
                    assertBatchWithinLimits(batch, limit);
                    actual.addAll(batch);
                    assertTrue(actual.size() <= expected.size(),
                        "Reader returned more records than expected");
                }
            }
            if (orderedReads()) assertEquals(expected, actual);
            else assertEquals(new java.util.HashSet<>(expected), new java.util.HashSet<>(actual));
            assertReaderReleased();
        }
        if (metadata.capabilities().boundedWrite()) {
            List<TRecord> batch = new ArrayList<>(sampleWriteBatch());
            assertBatchWithinLimits(batch, limit);
            try (ConnectorLifecycle.BoundedWriter<TRecord> writer =
                    openWriter(validConfig())) {
                writer.write(batch, limit);
                writer.flush();
            }
            assertWrittenBatch(batch);
            assertWriterReleased();
        }
    }

    @Test
    void rejectsOversizedWriteWithoutPartialEffects() {
        ConnectorMetadata metadata = connector().metadata();
        if (metadata.capabilities().boundedWrite()) {
            ConnectorLifecycle.BatchLimit limit = batchLimit();
            List<TRecord> oversized = new ArrayList<>(oversizedWriteBatch(limit));
            assertFalse(fitsBatchWithinLimits(oversized, limit));
            try (ConnectorLifecycle.BoundedWriter<TRecord> writer =
                    openWriter(validConfig())) {
                ConnectorException error = assertThrows(
                    ConnectorException.class,
                    () -> writer.write(oversized, limit));
                assertNotEquals(ConnectorException.ErrorCategory.UNKNOWN, error.category());
            }
            assertNoPartialWrite();
            assertWriterReleased();
        }
    }

    @Test
    void oversizedReadRecordFailsExplicitlyInsteadOfLookingLikeEndOfInput() {
        if (connector().metadata().capabilities().boundedRead()) {
            try (ConnectorLifecycle.BoundedReader<TRecord> reader =
                    openOversizedRecordReader(validConfig())) {
                ConnectorException error = assertThrows(
                    ConnectorException.class,
                    () -> reader.readBatch(new ConnectorLifecycle.BatchLimit(1, 1)));
                assertEquals(ConnectorException.ErrorCategory.DATA, error.category());
            }
            assertReaderReleased();
        }
    }

    @Test
    void cancellationReleasesReaderAndWriterResources() {
        ConnectorMetadata metadata = connector().metadata();
        if (metadata.capabilities().boundedRead()) {
            try (ConnectorLifecycle.BoundedReader<TRecord> reader =
                    openReader(validConfig())) {
                reader.cancel();
                assertReaderReleased();
            }
            assertReaderReleased();
        }
        if (metadata.capabilities().boundedWrite()) {
            try (ConnectorLifecycle.BoundedWriter<TRecord> writer =
                    openWriter(validConfig())) {
                writer.cancel();
                assertWriterReleased();
            }
            assertWriterReleased();
        }
    }

    @Test
    void failuresReleaseReaderAndWriterResources() {
        ConnectorCapabilities capabilities = connector().metadata().capabilities();
        if (capabilities.boundedRead()) {
            try (ConnectorLifecycle.BoundedReader<TRecord> reader =
                    openFailingReader(validConfig())) {
                assertThrows(ConnectorException.class,
                    () -> reader.readBatch(batchLimit()));
            }
            assertReaderReleased();
        }
        if (capabilities.boundedWrite()) {
            try (ConnectorLifecycle.BoundedWriter<TRecord> writer =
                    openFailingWriter(validConfig())) {
                assertThrows(ConnectorException.class,
                    () -> writer.write(sampleWriteBatch(), batchLimit()));
            }
            assertWriterReleased();
        }
    }

    @Test
    void reportsProviderFailuresAsTypedErrors() {
        ConnectorException failure = assertThrows(
            ConnectorException.class,
            this::invokeFailureScenario);
        assertNotEquals(ConnectorException.ErrorCategory.UNKNOWN, failure.category());
    }

    private void assertBatchWithinLimits(
        List<TRecord> batch,
        ConnectorLifecycle.BatchLimit limit
    ) {
        assertNotNull(batch);
        assertTrue(fitsBatchWithinLimits(batch, limit));
    }

    private boolean fitsBatchWithinLimits(
        List<TRecord> batch,
        ConnectorLifecycle.BatchLimit limit
    ) {
        if (batch == null || batch.size() > limit.maxRecords()) {
            return false;
        }
        int totalBytes = 0;
        ToIntFunction<TRecord> size = serializedSize();
        for (TRecord record : batch) {
            int recordBytes = size.applyAsInt(record);
            if (recordBytes < 0) {
                return false;
            }
            try {
                totalBytes = Math.addExact(totalBytes, recordBytes);
            } catch (ArithmeticException overflow) {
                return false;
            }
        }
        return totalBytes <= limit.maxBytes();
    }
}
