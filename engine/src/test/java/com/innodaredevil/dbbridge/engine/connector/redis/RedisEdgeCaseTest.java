package com.innodaredevil.dbbridge.engine.connector.redis;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import java.nio.charset.StandardCharsets;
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
class RedisEdgeCaseTest {
    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_REDIS_IMAGE", "redis:7.4-alpine"))
        .withExposedPorts(6379);

    private RedisConnector connector;

    @BeforeAll
    void setUp() {
        connector = new RedisConnector();
    }

    private ConnectorConfig config(int db, Map<String, String> extra) {
        Map<String, String> options = new LinkedHashMap<>();
        options.put("host", REDIS.getHost());
        options.put("port", String.valueOf(REDIS.getMappedPort(6379)));
        options.put("database", String.valueOf(db));
        options.putAll(extra);
        return new ConnectorConfig("redis", options, null, Duration.ofSeconds(5));
    }

    private RedisClient client(int db) {
        return RedisClient.create(
            "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379) + "/" + db);
    }

    @Test
    void roundTripsAllSupportedTypesIncludingBinaryPayloads() {
        byte[] binValue = new byte[] {0, 1, 127, (byte) 128, (byte) 255};
        List<RedisRecord> batch = List.of(
            RedisRecord.string(bytes("edge:str"), binValue, -1L),
            RedisRecord.hash(bytes("edge:hash"),
                Map.of("field", binValue, "name", bytes("alpha")), -1L),
            RedisRecord.list(bytes("edge:list"),
                List.of(bytes("first"), binValue), -1L),
            RedisRecord.set(bytes("edge:set"),
                List.of(bytes("m2"), bytes("m1")), -1L),
            RedisRecord.zset(bytes("edge:zset"),
                List.of(new RedisRecord.ScoredMember(1.5, bytes("low")),
                    new RedisRecord.ScoredMember(9.25, bytes("high"))), -1L));
        ConnectorLifecycle.BatchLimit limit = new ConnectorLifecycle.BatchLimit(10, 4096);
        ConnectorConfig cfg = config(3, Map.of("keyPattern", "edge:*", "scanCount", "1"));
        try (RedisWriter writer = connector.openWriter(cfg)) {
            writer.write(batch, limit);
        }
        Map<String, RedisRecord> readBack = new LinkedHashMap<>();
        try (RedisReader reader = connector.openReader(cfg)) {
            while (true) {
                List<RedisRecord> page = reader.readBatch(
                    new ConnectorLifecycle.BatchLimit(2, 4096));
                if (page.isEmpty()) break;
                for (RedisRecord record : page) {
                    readBack.put(record.keyUtf8(), record);
                }
            }
        }
        assertEquals(5, readBack.size());
        assertArrayEquals(binValue, readBack.get("edge:str").stringValue());
        assertArrayEquals(binValue, readBack.get("edge:hash").hashValue().get("field"));
        assertArrayEquals(binValue, readBack.get("edge:list").listOrSetValue().get(1));
        assertEquals(2, readBack.get("edge:set").listOrSetValue().size());
        assertEquals(9.25, readBack.get("edge:zset").zsetValue().get(1).score());
    }

    @Test
    void respectsTtlPreserveDropAndAlreadyExpiredRecords() {
        ConnectorLifecycle.BatchLimit limit = new ConnectorLifecycle.BatchLimit(10, 4096);
        try (RedisWriter writer = connector.openWriter(
            config(4, Map.of("ttlPolicy", "PRESERVE")))) {
            writer.write(List.of(
                RedisRecord.string(bytes("ttl:keep"), bytes("v1"), 60_000L),
                RedisRecord.string(bytes("ttl:expired"), bytes("v2"), 0L)), limit);
        }
        try (RedisWriter writer = connector.openWriter(
            config(4, Map.of("ttlPolicy", "DROP")))) {
            writer.write(List.of(
                RedisRecord.string(bytes("ttl:drop"), bytes("v3"), 60_000L)), limit);
        }
        RedisClient client = client(4);
        try (StatefulRedisConnection<byte[], byte[]> conn =
                client.connect(ByteArrayCodec.INSTANCE)) {
            assertTrue(conn.sync().pttl(bytes("ttl:keep")) > 0L);
            assertNull(conn.sync().get(bytes("ttl:expired")));
            assertEquals(-1L, conn.sync().pttl(bytes("ttl:drop")));
        } finally {
            client.shutdown();
        }
    }

    @Test
    void enforcesSkipExistingAndReportsPartialConflictWrites() {
        ConnectorLifecycle.BatchLimit limit = new ConnectorLifecycle.BatchLimit(10, 4096);
        RedisClient client = client(5);
        try (StatefulRedisConnection<byte[], byte[]> conn =
                client.connect(ByteArrayCodec.INSTANCE)) {
            conn.sync().set(bytes("conflict:existing"), bytes("original"));
        } finally {
            client.shutdown();
        }
        try (RedisWriter writer = connector.openWriter(
            config(5, Map.of("overwritePolicy", "SKIP_EXISTING")))) {
            writer.write(List.of(
                RedisRecord.string(bytes("conflict:existing"), bytes("changed"), -1L),
                RedisRecord.string(bytes("conflict:skipped_ok"), bytes("new"), -1L)), limit);
        }
        try (RedisWriter writer = connector.openWriter(
            config(5, Map.of("overwritePolicy", "FAIL_ON_CONFLICT")))) {
            ConnectorException error = assertThrows(ConnectorException.class,
                () -> writer.write(List.of(
                    RedisRecord.string(bytes("conflict:existing"), bytes("changed"), -1L),
                    RedisRecord.string(bytes("conflict:after_err"), bytes("kept"), -1L)),
                    limit));
            assertEquals("REDIS_PARTIAL_WRITE", error.vendorCode());
        }
        RedisClient verify = client(5);
        try (StatefulRedisConnection<byte[], byte[]> conn =
                verify.connect(ByteArrayCodec.INSTANCE)) {
            assertArrayEquals(bytes("original"), conn.sync().get(bytes("conflict:existing")));
            assertArrayEquals(bytes("new"), conn.sync().get(bytes("conflict:skipped_ok")));
            assertArrayEquals(bytes("kept"), conn.sync().get(bytes("conflict:after_err")));
        } finally {
            verify.shutdown();
        }
    }

    @Test
    void rejectsUnsupportedStreamTypeAndClosedHandles() {
        RedisClient client = client(6);
        try (StatefulRedisConnection<byte[], byte[]> conn =
                client.connect(ByteArrayCodec.INSTANCE)) {
            conn.sync().xadd(bytes("stream:1"), Map.of(bytes("k"), bytes("v")));
        } finally {
            client.shutdown();
        }
        try (RedisReader reader = connector.openReader(
            config(6, Map.of("keyPattern", "stream:*")))) {
            ConnectorException error = assertThrows(ConnectorException.class,
                () -> reader.readBatch(new ConnectorLifecycle.BatchLimit(5, 4096)));
            assertEquals("REDIS_UNSUPPORTED_TYPE", error.vendorCode());
        }
        RedisReader closedReader = connector.openReader(config(6, Map.of()));
        closedReader.close();
        assertEquals("REDIS_READER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedReader.readBatch(new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
        RedisWriter closedWriter = connector.openWriter(config(6, Map.of()));
        closedWriter.close();
        assertEquals("REDIS_WRITER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedWriter.write(new ArrayList<>(),
                    new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
