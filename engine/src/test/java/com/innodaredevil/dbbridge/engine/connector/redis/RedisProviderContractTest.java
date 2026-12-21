package com.innodaredevil.dbbridge.engine.connector.redis;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Comparator;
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
class RedisProviderContractTest
    extends ConnectorProviderContractTest<RedisDiscovery, RedisRecord> {
    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_REDIS_IMAGE", "redis:7.4-alpine"))
        .withExposedPorts(6379);

    private RedisConnector connector;
    private RedisReader reader;
    private RedisWriter writer;

    @BeforeAll
    void seedRedis() {
        connector = new RedisConnector();
        RedisClient client = RedisClient.create(
            "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379) + "/0");
        try (StatefulRedisConnection<byte[], byte[]> conn =
                client.connect(ByteArrayCodec.INSTANCE)) {
            conn.sync().set(bytes("read:1"), bytes("alpha"));
            conn.sync().set(bytes("read:2"), new byte[] {0, 1, 2, (byte) 255});
            conn.sync().select(2);
            conn.sync().xadd(bytes("bad:stream"), Map.of(bytes("k"), bytes("v")));
            conn.sync().set(bytes("write:1"), bytes("existing"));
        } finally {
            client.shutdown();
        }
    }

    @Override protected Connector connector() { return connector; }
    @Override protected boolean orderedReads() { return false; }

    @Override
    protected ConnectorConfig validConfig() {
        return new ConnectorConfig("redis",
            Map.of("host", REDIS.getHost(),
                "port", String.valueOf(REDIS.getMappedPort(6379)),
                "database", "0", "keyPattern", "read:*"),
            null, Duration.ofSeconds(5));
    }

    private ConnectorConfig writeConfig() {
        return new ConnectorConfig("redis",
            Map.of("host", REDIS.getHost(),
                "port", String.valueOf(REDIS.getMappedPort(6379)),
                "database", "1", "overwritePolicy", "OVERWRITE", "ttlPolicy", "PRESERVE"),
            null, Duration.ofSeconds(5));
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return new ConnectorConfig("redis",
            Map.of("host", "127.0.0.1", "port", "1"),
            null, Duration.ofSeconds(2));
    }

    @Override
    protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(2, 256);
    }

    @Override protected void testConnection(ConnectorConfig config) { connector.testConnection(config); }
    @Override protected RedisDiscovery discover(ConnectorConfig config) { return connector.discover(config); }

    @Override
    protected RedisReader openReader(ConnectorConfig config) {
        return reader = connector.openReader(config);
    }

    @Override
    protected RedisReader openFailingReader(ConnectorConfig config) {
        ConnectorConfig failConfig = new ConnectorConfig("redis",
            Map.of("host", REDIS.getHost(),
                "port", String.valueOf(REDIS.getMappedPort(6379)),
                "database", "2", "keyPattern", "bad:*"),
            null, Duration.ofSeconds(5));
        return reader = connector.openReader(failConfig);
    }

    @Override
    protected RedisReader openOversizedRecordReader(ConnectorConfig config) {
        return openReader(config);
    }

    @Override
    protected RedisWriter openWriter(ConnectorConfig config) {
        return writer = connector.openWriter(writeConfig());
    }

    @Override
    protected RedisWriter openFailingWriter(ConnectorConfig config) {
        ConnectorConfig conflictConfig = new ConnectorConfig("redis",
            Map.of("host", REDIS.getHost(),
                "port", String.valueOf(REDIS.getMappedPort(6379)),
                "database", "2", "overwritePolicy", "FAIL_ON_CONFLICT"),
            null, Duration.ofSeconds(5));
        return writer = connector.openWriter(conflictConfig);
    }

    @Override
    protected List<RedisRecord> sampleWriteBatch() {
        return List.of(RedisRecord.string(bytes("write:1"), bytes("hello"), -1L));
    }

    @Override
    protected List<RedisRecord> expectedReadRecords() {
        List<RedisRecord> items = List.of(
            RedisRecord.string(bytes("read:1"), bytes("alpha"), -1L),
            RedisRecord.string(bytes("read:2"), new byte[] {0, 1, 2, (byte) 255}, -1L));
        return items.stream().sorted(Comparator.comparing(RedisRecord::keyUtf8)).toList();
    }

    @Override
    protected List<RedisRecord> oversizedWriteBatch(ConnectorLifecycle.BatchLimit limit) {
        return List.of(RedisRecord.string(bytes("write:big"), new byte[limit.maxBytes() + 1], -1L));
    }

    @Override protected ToIntFunction<RedisRecord> serializedSize() { return RedisRecord::serializedSize; }

    @Override
    protected void assertWrittenBatch(List<RedisRecord> expected) {
        RedisClient client = RedisClient.create(
            "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379) + "/1");
        try (StatefulRedisConnection<byte[], byte[]> conn =
                client.connect(ByteArrayCodec.INSTANCE)) {
            assertArrayEquals(bytes("hello"), conn.sync().get(bytes("write:1")));
        } finally {
            client.shutdown();
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        RedisClient client = RedisClient.create(
            "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379) + "/1");
        try (StatefulRedisConnection<byte[], byte[]> conn =
                client.connect(ByteArrayCodec.INSTANCE)) {
            assertNull(conn.sync().get(bytes("write:big")));
        } finally {
            client.shutdown();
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

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
