package com.innodaredevil.dbbridge.engine.connector.cassandra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.datastax.oss.driver.api.core.DefaultConsistencyLevel;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CassandraConfigTest {
    @Test
    void parsesDefaultsContactPointsAndConsistency() {
        ConnectorConfig config = new ConnectorConfig(
            "cassandra",
            Map.of(
                "contactPoints", "127.0.0.1, node2.local",
                "keyspace", "events_ks",
                "localDatacenter", "datacenter1"),
            null,
            Duration.ofSeconds(5));
        CassandraConfig.Settings settings = CassandraConfig.parse(config, id -> null);

        assertEquals(List.of("127.0.0.1", "node2.local"), settings.contactPoints());
        assertEquals(9042, settings.port());
        assertEquals("events_ks", settings.keyspace());
        assertEquals("datacenter1", settings.localDatacenter());
        assertEquals(500, settings.pageSize());
        assertEquals(DefaultConsistencyLevel.LOCAL_QUORUM, settings.consistency());
        assertFalse(settings.allowFullScan());
    }

    @Test
    void rejectsInvalidKeyspaceConsistencyAndUnsupportedOption() {
        assertThrows(ConnectorException.class, () -> CassandraConfig.parse(
            new ConnectorConfig("cassandra",
                Map.of("contactPoints", "localhost", "keyspace", "bad-ks!",
                    "localDatacenter", "dc1"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> CassandraConfig.parse(
            new ConnectorConfig("cassandra",
                Map.of("contactPoints", "localhost", "keyspace", "ks",
                    "localDatacenter", "dc1", "consistencyLevel", "ANY"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> CassandraConfig.parse(
            new ConnectorConfig("cassandra",
                Map.of("contactPoints", "localhost", "keyspace", "ks",
                    "localDatacenter", "dc1", "extra", "1"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> CassandraConfig.parse(
            new ConnectorConfig("cassandra",
                Map.of("contactPoints", "localhost", "keyspace", "ks",
                    "localDatacenter", "dc1", "allowFullScan", "yes"),
                null, Duration.ofSeconds(5)), id -> null));
    }

    @Test
    void enforcesAuthSecretAndTlsRules() {
        assertThrows(ConnectorException.class, () -> CassandraConfig.parse(
            new ConnectorConfig("cassandra",
                Map.of("contactPoints", "localhost", "keyspace", "ks",
                    "localDatacenter", "dc1", "username", "cassandra"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> CassandraConfig.parse(
            new ConnectorConfig("cassandra",
                Map.of("contactPoints", "localhost", "keyspace", "ks",
                    "localDatacenter", "dc1", "tlsCAFile", "/tmp/ca.pem"),
                null, Duration.ofSeconds(5)), id -> null));
    }

    @Test
    void quotesValidIdentifiersAndComputesRowSize() {
        assertEquals("\"orders_2026\"", CassandraConfig.quoteIdentifier("orders_2026"));
        assertThrows(ConnectorException.class,
            () -> CassandraConfig.quoteIdentifier("orders; DROP TABLE x"));
        CassandraRow row = new CassandraRow(Map.of("id", "abc-123", "count", 42), 60);
        assertTrue(row.serializedSize() > 10);
        assertEquals(60, row.ttlSeconds());
    }
}
