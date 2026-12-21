package com.innodaredevil.dbbridge.engine.connector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NoSqlUriOptionsTest {
    @Test
    void normalizesAllFiveNoSqlSchemes() {
        ConnectorConfig redis = ConnectionConfigNormalizer.fromUri(
            "rediss://example.com:6380/2", "redis-sec", Duration.ofSeconds(5));
        assertEquals("redis", redis.connectorId());
        assertEquals("2", redis.options().get("database"));
        assertEquals("REQUIRED", redis.options().get("tlsMode"));

        ConnectorConfig cassandra = ConnectionConfigNormalizer.fromUri(
            "cassandra://example.com:9042/events_ks", null, Duration.ofSeconds(5));
        assertEquals("cassandra", cassandra.connectorId());
        assertEquals("example.com", cassandra.options().get("contactPoints"));
        assertEquals("events_ks", cassandra.options().get("keyspace"));

        ConnectorConfig couchdb = ConnectionConfigNormalizer.fromUri(
            "couchdbs://example.com:6984/orders", "cdb-sec", Duration.ofSeconds(5));
        assertEquals("couchdb", couchdb.connectorId());
        assertEquals("orders", couchdb.options().get("database"));
        assertEquals("REQUIRED", couchdb.options().get("tlsMode"));

        ConnectorConfig dynamodb = ConnectionConfigNormalizer.fromUri(
            "dynamodb://us-east-1/orders_table", null, Duration.ofSeconds(5));
        assertEquals("dynamodb", dynamodb.connectorId());
        assertEquals("us-east-1", dynamodb.options().get("region"));
        assertEquals("orders_table", dynamodb.options().get("table"));

        ConnectorConfig couchbase = ConnectionConfigNormalizer.fromUri(
            "couchbases://example.com:11207/sample_bucket", "cb-sec", Duration.ofSeconds(5));
        assertEquals("couchbase", couchbase.connectorId());
        assertEquals("sample_bucket", couchbase.options().get("bucket"));
        assertTrue(couchbase.options().get("connectionString").startsWith("couchbases://"));
        assertEquals("REQUIRED", couchbase.options().get("tlsMode"));
    }

    @Test
    void rejectsPinnedDestinationWhenNoSqlTlsIsRequired() {
        for (String id : List.of("redis", "cassandra", "couchdb", "couchbase")) {
            ConnectorConfig config = new ConnectorConfig(
                id, Map.of("host", "db.example", "tlsMode", "REQUIRED"),
                null, Duration.ofSeconds(5));
            assertThrows(IllegalArgumentException.class,
                () -> ConnectionConfigNormalizer.validateConfig(
                    config, host -> List.of(InetAddress.getByName("93.184.216.34"))));
        }
    }
}
