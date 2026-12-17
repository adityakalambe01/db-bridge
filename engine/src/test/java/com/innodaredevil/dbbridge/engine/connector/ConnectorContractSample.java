package com.innodaredevil.dbbridge.engine.connector;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class ConnectorContractSample {
    private static final List<String> RECORDS = List.of("one", "two", "three");
    private boolean readerReleased;
    private boolean writerReleased;
    private final List<String> written = new ArrayList<>();

    Connector connector() {
        return new SampleSqlConnector();
    }

    List<String> records() {
        return RECORDS;
    }

    void testConnection(ConnectorConfig config) {
        if (config.connectorId().equals("invalid")) {
            throw new ConnectorException(
                ConnectorException.ErrorCategory.CONFIGURATION,
                "BAD_CONFIG",
                false,
                "Invalid contract-test configuration");
        }
    }

    List<String> discover(ConnectorConfig config) {
        return List.of("namespace.table");
    }

    ConnectorLifecycle.BoundedReader<String> openReader() {
        readerReleased = false;
        return new ConnectorLifecycle.BoundedReader<>() {
            private int cursor;

            @Override
            public List<String> readBatch(ConnectorLifecycle.BatchLimit limit) {
                if (cursor < RECORDS.size()
                    && RECORDS.get(cursor).length() > limit.maxBytes()) {
                    throw dataError("RECORD_TOO_LARGE");
                }
                int start = cursor;
                int bytes = 0;
                while (cursor < RECORDS.size()
                    && cursor - start < limit.maxRecords()
                    && bytes + RECORDS.get(cursor).length() <= limit.maxBytes()) {
                    bytes += RECORDS.get(cursor++).length();
                }
                return RECORDS.subList(start, cursor);
            }

            @Override
            public void cancel() {
                cursor = RECORDS.size();
                readerReleased = true;
            }

            @Override
            public void close() {
                readerReleased = true;
            }
        };
    }

    ConnectorLifecycle.BoundedReader<String> openFailingReader() {
        return failingReader("READ_FAILURE");
    }

    ConnectorLifecycle.BoundedReader<String> openOversizedRecordReader() {
        return failingReader("RECORD_TOO_LARGE");
    }

    private ConnectorLifecycle.BoundedReader<String> failingReader(String vendorCode) {
        readerReleased = false;
        return new ConnectorLifecycle.BoundedReader<>() {
            @Override
            public List<String> readBatch(ConnectorLifecycle.BatchLimit limit) {
                throw dataError(vendorCode);
            }

            @Override
            public void cancel() {
                readerReleased = true;
            }

            @Override
            public void close() {
                readerReleased = true;
            }
        };
    }

    ConnectorLifecycle.BoundedWriter<String> openWriter() {
        writerReleased = false;
        written.clear();
        return new ConnectorLifecycle.BoundedWriter<>() {
            @Override
            public void write(
                List<String> records,
                ConnectorLifecycle.BatchLimit limit
            ) {
                long bytes = records.stream().mapToLong(String::length).sum();
                if (records.size() > limit.maxRecords() || bytes > limit.maxBytes()) {
                    throw new ConnectorException(
                        ConnectorException.ErrorCategory.CONFIGURATION,
                        "BATCH_TOO_LARGE",
                        false,
                        "Contract-test batch exceeds its limit");
                }
                written.addAll(records);
            }

            @Override
            public void flush() {
            }

            @Override
            public void cancel() {
                written.clear();
                writerReleased = true;
            }

            @Override
            public void close() {
                writerReleased = true;
            }
        };
    }

    ConnectorLifecycle.BoundedWriter<String> openFailingWriter() {
        writerReleased = false;
        return new ConnectorLifecycle.BoundedWriter<>() {
            @Override
            public void write(
                List<String> records,
                ConnectorLifecycle.BatchLimit limit
            ) {
                throw dataError("WRITE_FAILURE");
            }

            @Override
            public void flush() {
            }

            @Override
            public void cancel() {
                writerReleased = true;
            }

            @Override
            public void close() {
                writerReleased = true;
            }
        };
    }

    void assertWritten(List<String> expected) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, written);
    }

    void assertNoWrite() {
        org.junit.jupiter.api.Assertions.assertTrue(written.isEmpty());
    }

    void assertReaderReleased() {
        org.junit.jupiter.api.Assertions.assertTrue(readerReleased);
    }

    void assertWriterReleased() {
        org.junit.jupiter.api.Assertions.assertTrue(writerReleased);
    }

    void fail() {
        throw new ConnectorException(
            ConnectorException.ErrorCategory.TIMEOUT,
            "QUERY_TIMEOUT",
            true,
            "Contract-test operation timed out");
    }

    private ConnectorException dataError(String vendorCode) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA,
            vendorCode,
            false,
            "Contract-test data operation failed");
    }

    private static final class SampleSqlConnector implements SqlConnector {
        private final ConnectorCapabilities capabilities = new ConnectorCapabilities(
            true, true, true, true, false, false, false, false, false, false);

        @Override
        public ConnectorMetadata metadata() {
            return new ConnectorMetadata(
                "contract-test",
                "Contract test provider",
                ConnectorFamily.SQL,
                "Test driver",
                "1",
                "1",
                new ConnectorConfig.ConfigSchema(List.of(
                    new ConnectorConfig.ConfigField(
                        "host",
                        "Host",
                        ConnectorConfig.FieldKind.HOST,
                        true,
                        false))),
                capabilities);
        }

        @Override
        public Set<ConnectorCapability> implementedCapabilities() {
            return Set.of(
                ConnectorCapability.CONNECTION_TEST,
                ConnectorCapability.DISCOVERY,
                ConnectorCapability.BOUNDED_READ,
                ConnectorCapability.BOUNDED_WRITE);
        }
    }
}
