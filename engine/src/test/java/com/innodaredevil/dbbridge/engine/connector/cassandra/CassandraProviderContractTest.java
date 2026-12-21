package com.innodaredevil.dbbridge.engine.connector.cassandra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.datastax.oss.driver.api.core.CqlSession;
import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CassandraProviderContractTest
    extends ConnectorProviderContractTest<CassandraDiscovery, CassandraRow> {
    @Container
    private static final GenericContainer<?> CASSANDRA = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_CASSANDRA_IMAGE", "cassandra:5.0"))
        .withExposedPorts(9042)
        .withStartupTimeout(Duration.ofMinutes(3));

    private CassandraConnector connector;
    private CassandraReader reader;
    private CassandraWriter writer;

    @BeforeAll
    void seedKeyspace() {
        connector = new CassandraConnector();
        try (CqlSession session = CqlSession.builder()
            .addContactPoint(new InetSocketAddress(
                CASSANDRA.getHost(), CASSANDRA.getMappedPort(9042)))
            .withLocalDatacenter("datacenter1")
            .build()) {
            session.execute("CREATE KEYSPACE IF NOT EXISTS dbbridge "
                + "WITH replication = {'class':'SimpleStrategy','replication_factor':1}");
            session.execute("CREATE TABLE IF NOT EXISTS dbbridge.items "
                + "(id text PRIMARY KEY, name text)");
            session.execute("INSERT INTO dbbridge.items (id, name) VALUES ('1', 'alpha')");
            session.execute("INSERT INTO dbbridge.items (id, name) VALUES ('2', 'beta')");
        }
    }

    @Override protected Connector connector() { return connector; }
    @Override protected boolean orderedReads() { return false; }

    @Override
    protected ConnectorConfig validConfig() {
        return new ConnectorConfig("cassandra",
            Map.of("contactPoints", CASSANDRA.getHost(),
                "port", String.valueOf(CASSANDRA.getMappedPort(9042)),
                "keyspace", "dbbridge",
                "localDatacenter", "datacenter1",
                "table", "items",
                "allowFullScan", "true"),
            null, Duration.ofSeconds(10));
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return new ConnectorConfig("cassandra",
            Map.of("contactPoints", "127.0.0.1", "port", "1",
                "keyspace", "dbbridge", "localDatacenter", "datacenter1"),
            null, Duration.ofSeconds(2));
    }

    @Override
    protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(2, 256);
    }

    @Override protected void testConnection(ConnectorConfig config) { connector.testConnection(config); }
    @Override protected CassandraDiscovery discover(ConnectorConfig config) { return connector.discover(config); }

    @Override
    protected CassandraReader openReader(ConnectorConfig config) {
        return reader = connector.openReader(config, "items", null);
    }

    @Override
    protected CassandraReader openFailingReader(ConnectorConfig config) {
        return reader = connector.openReader(config, "missing_table", null);
    }

    @Override
    protected CassandraReader openOversizedRecordReader(ConnectorConfig config) {
        return openReader(config);
    }

    @Override
    protected CassandraWriter openWriter(ConnectorConfig config) {
        return writer = connector.openWriter(config, "items");
    }

    @Override
    protected CassandraWriter openFailingWriter(ConnectorConfig config) {
        return writer = connector.openWriter(config, "missing_table");
    }

    @Override
    protected List<CassandraRow> sampleWriteBatch() {
        return List.of(new CassandraRow(Map.of("id", "100", "name", "gamma"), 0));
    }

    @Override
    protected List<CassandraRow> expectedReadRecords() {
        return List.of(
            new CassandraRow(Map.of("id", "1", "name", "alpha"), 0),
            new CassandraRow(Map.of("id", "2", "name", "beta"), 0));
    }

    @Override
    protected List<CassandraRow> oversizedWriteBatch(ConnectorLifecycle.BatchLimit limit) {
        return List.of(new CassandraRow(
            Map.of("id", "big", "name", "x".repeat(limit.maxBytes() + 1)), 0));
    }

    @Override protected ToIntFunction<CassandraRow> serializedSize() { return CassandraRow::serializedSize; }

    @Override
    protected void assertWrittenBatch(List<CassandraRow> expected) {
        try (CqlSession session = CqlSession.builder()
            .addContactPoint(new InetSocketAddress(
                CASSANDRA.getHost(), CASSANDRA.getMappedPort(9042)))
            .withLocalDatacenter("datacenter1")
            .withKeyspace("dbbridge")
            .build()) {
            var row = session.execute("SELECT name FROM items WHERE id = '100'").one();
            assertEquals("gamma", row.getString("name"));
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        try (CqlSession session = CqlSession.builder()
            .addContactPoint(new InetSocketAddress(
                CASSANDRA.getHost(), CASSANDRA.getMappedPort(9042)))
            .withLocalDatacenter("datacenter1")
            .withKeyspace("dbbridge")
            .build()) {
            assertNull(session.execute("SELECT name FROM items WHERE id = 'big'").one());
        }
    }

    @Override
    protected void assertReaderReleased() {
        assertTrue(reader == null || reader.isClosed());
    }

    @Override
    protected void assertWriterReleased() {
        assertTrue(writer == null || writer.isClosed());
    }

    @Override
    protected void invokeFailureScenario() {
        connector.testConnection(invalidConfig());
    }
}
