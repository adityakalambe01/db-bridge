package com.innodaredevil.dbbridge.engine.connector.cassandra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.datastax.oss.driver.api.core.CqlSession;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CassandraEdgeCaseTest {
    @Container
    private static final GenericContainer<?> CASSANDRA = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_CASSANDRA_IMAGE", "cassandra:5.0"))
        .withExposedPorts(9042)
        .withStartupTimeout(Duration.ofMinutes(3));

    private CassandraConnector connector;

    @BeforeAll
    void seedSchema() {
        connector = new CassandraConnector();
        try (CqlSession session = openSession()) {
            session.execute("CREATE KEYSPACE IF NOT EXISTS dbbridge_edge "
                + "WITH replication = {'class':'SimpleStrategy','replication_factor':1}");
            session.execute("CREATE TABLE IF NOT EXISTS dbbridge_edge.events ("
                + "tenant text, seq int, payload text, PRIMARY KEY ((tenant), seq))");
            session.execute("CREATE TABLE IF NOT EXISTS dbbridge_edge.events_ttl ("
                + "tenant text, seq int, payload text, PRIMARY KEY ((tenant), seq))");
            for (int i = 1; i <= 5; i++) {
                session.execute("INSERT INTO dbbridge_edge.events (tenant, seq, payload) "
                    + "VALUES ('t1', ?, ?)", i, "evt-" + i);
            }
        }
    }

    private CqlSession openSession() {
        return CqlSession.builder()
            .addContactPoint(new InetSocketAddress(
                CASSANDRA.getHost(), CASSANDRA.getMappedPort(9042)))
            .withLocalDatacenter("datacenter1")
            .build();
    }

    private ConnectorConfig config(Map<String, String> extra) {
        Map<String, String> options = new LinkedHashMap<>();
        options.put("contactPoints", CASSANDRA.getHost());
        options.put("port", String.valueOf(CASSANDRA.getMappedPort(9042)));
        options.put("keyspace", "dbbridge_edge");
        options.put("localDatacenter", "datacenter1");
        options.put("table", "events");
        options.put("allowFullScan", "true");
        options.putAll(extra);
        return new ConnectorConfig("cassandra", options, null, Duration.ofSeconds(10));
    }

    @Test
    void discoversPartitionAndClusteringKeys() {
        CassandraDiscovery discovery = connector.discover(config(Map.of()));
        CassandraDiscovery.CassandraTable table = discovery.tables().stream()
            .filter(t -> "events".equals(t.name()))
            .findFirst().orElseThrow();
        assertEquals(List.of("tenant"), table.partitionKeys());
        assertEquals(List.of("seq"), table.clusteringKeys());
        assertEquals(3, table.columns().size());
    }

    @Test
    void paginatesWithSavedPagingStateWithoutLosingRows() {
        ConnectorConfig paged = config(Map.of("pageSize", "2"));
        ConnectorLifecycle.BatchLimit limit = new ConnectorLifecycle.BatchLimit(2, 4096);
        List<CassandraRow> collected = new ArrayList<>();
        ByteBuffer savedState;
        try (CassandraReader reader = connector.openReader(paged, "events", null)) {
            List<CassandraRow> firstPage = reader.readBatch(limit);
            assertEquals(2, firstPage.size());
            collected.addAll(firstPage);
            savedState = reader.pagingState();
            assertNotNull(savedState);
        }
        try (CassandraReader resumed = connector.openReader(paged, "events", savedState)) {
            while (true) {
                List<CassandraRow> page = resumed.readBatch(limit);
                if (page.isEmpty()) break;
                collected.addAll(page);
            }
        }
        assertEquals(5, collected.size());
    }

    @Test
    void enforcesFullScanGuardAndAppliesPerRowTtl() {
        ConnectorException blocked = assertThrows(ConnectorException.class,
            () -> connector.openReader(
                config(Map.of("allowFullScan", "false")), "events", null));
        assertEquals(ConnectorException.ErrorCategory.CONFIGURATION, blocked.category());
        try (CassandraWriter writer = connector.openWriter(config(Map.of()), "events_ttl")) {
            writer.write(List.of(new CassandraRow(
                Map.of("tenant", "ttl-t", "seq", 99, "payload", "ephemeral"), 120)),
                new ConnectorLifecycle.BatchLimit(5, 4096));
        }
        try (CqlSession session = openSession()) {
            var row = session.execute(
                "SELECT TTL(payload) AS ttl_sec FROM dbbridge_edge.events_ttl "
                    + "WHERE tenant = 'ttl-t' AND seq = 99").one();
            assertNotNull(row);
            assertTrue(row.getInt("ttl_sec") > 0);
        }
    }

    @Test
    void translatesMissingTableAndRejectsClosedHandles() {
        try (CassandraReader reader = connector.openReader(
            config(Map.of()), "does_not_exist", null)) {
            ConnectorException error = assertThrows(ConnectorException.class,
                () -> reader.readBatch(new ConnectorLifecycle.BatchLimit(1, 256)));
            assertEquals("CASSANDRA_INVALID_QUERY", error.vendorCode());
        }
        CassandraReader closedReader = connector.openReader(config(Map.of()), "events", null);
        closedReader.close();
        assertEquals("CASSANDRA_READER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedReader.readBatch(new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
        CassandraWriter closedWriter = connector.openWriter(config(Map.of()), "events");
        closedWriter.close();
        assertEquals("CASSANDRA_WRITER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedWriter.write(List.of(),
                    new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
    }
}
