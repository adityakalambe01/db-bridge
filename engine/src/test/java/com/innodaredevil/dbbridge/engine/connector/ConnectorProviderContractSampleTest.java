package com.innodaredevil.dbbridge.engine.connector;

import java.time.Duration;
import java.util.List;
import java.util.function.ToIntFunction;

class ConnectorProviderContractSampleTest
    extends ConnectorProviderContractTest<List<String>, String> {
    private final ConnectorContractSample sample = new ConnectorContractSample();

    @Override
    protected Connector connector() {
        return sample.connector();
    }

    @Override
    protected ConnectorConfig validConfig() {
        return config("contract-test");
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return config("invalid");
    }

    private ConnectorConfig config(String connectorId) {
        return new ConnectorConfig(
            connectorId,
            java.util.Map.of(),
            null,
            Duration.ofSeconds(5));
    }

    @Override
    protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(3, 32);
    }

    @Override
    protected void testConnection(ConnectorConfig config) {
        sample.testConnection(config);
    }

    @Override
    protected List<String> discover(ConnectorConfig config) {
        return sample.discover(config);
    }

    @Override
    protected ConnectorLifecycle.BoundedReader<String> openReader(
        ConnectorConfig config
    ) {
        return sample.openReader();
    }

    @Override
    protected ConnectorLifecycle.BoundedReader<String> openFailingReader(
        ConnectorConfig config
    ) {
        return sample.openFailingReader();
    }

    @Override
    protected ConnectorLifecycle.BoundedReader<String> openOversizedRecordReader(
        ConnectorConfig config
    ) {
        return sample.openOversizedRecordReader();
    }

    @Override
    protected ConnectorLifecycle.BoundedWriter<String> openWriter(
        ConnectorConfig config
    ) {
        return sample.openWriter();
    }

    @Override
    protected ConnectorLifecycle.BoundedWriter<String> openFailingWriter(
        ConnectorConfig config
    ) {
        return sample.openFailingWriter();
    }

    @Override
    protected List<String> sampleWriteBatch() {
        return sample.records();
    }

    @Override
    protected List<String> expectedReadRecords() {
        return sample.records();
    }

    @Override
    protected List<String> oversizedWriteBatch(
        ConnectorLifecycle.BatchLimit limit
    ) {
        return List.of("x".repeat(limit.maxBytes() + 1));
    }

    @Override
    protected ToIntFunction<String> serializedSize() {
        return String::length;
    }

    @Override
    protected void assertWrittenBatch(List<String> expected) {
        sample.assertWritten(expected);
    }

    @Override
    protected void assertNoPartialWrite() {
        sample.assertNoWrite();
    }

    @Override
    protected void assertReaderReleased() {
        sample.assertReaderReleased();
    }

    @Override
    protected void assertWriterReleased() {
        sample.assertWriterReleased();
    }

    @Override
    protected void invokeFailureScenario() {
        sample.fail();
    }
}
