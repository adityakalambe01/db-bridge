package com.innodaredevil.dbbridge.engine.connector.redis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RedisConfigTest {
    @Test
    void parsesDefaultsAndPolicies() {
        ConnectorConfig config = new ConnectorConfig(
            "redis", Map.of("host", "localhost"), null, Duration.ofSeconds(5));
        RedisConfig.Settings settings = RedisConfig.parse(config, id -> null);

        assertEquals("localhost", settings.host());
        assertEquals(6379, settings.port());
        assertEquals(0, settings.database());
        assertEquals("*", settings.keyPattern());
        assertEquals(100, settings.scanCount());
        assertEquals(RedisConfig.OverwritePolicy.OVERWRITE, settings.overwritePolicy());
        assertEquals(RedisConfig.TtlPolicy.PRESERVE, settings.ttlPolicy());
    }

    @Test
    void rejectsInvalidDatabasePortAndUnsupportedOption() {
        assertThrows(ConnectorException.class, () -> RedisConfig.parse(
            new ConnectorConfig("redis", Map.of("host", "localhost", "database", "16"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> RedisConfig.parse(
            new ConnectorConfig("redis", Map.of("host", "localhost", "port", "70000"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> RedisConfig.parse(
            new ConnectorConfig("redis", Map.of("host", "localhost", "unknown", "x"),
                null, Duration.ofSeconds(5)), id -> null));
    }

    @Test
    void requiresSecretForUsernameAndRejectsCaWithoutTls() {
        assertThrows(ConnectorException.class, () -> RedisConfig.parse(
            new ConnectorConfig("redis", Map.of("host", "localhost", "username", "app"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> RedisConfig.parse(
            new ConnectorConfig("redis",
                Map.of("host", "localhost", "tlsCAFile", "/tmp/ca.pem"),
                null, Duration.ofSeconds(5)), id -> null));
    }

    @Test
    void doesNotLeakSecretValueInErrorMessages() {
        ConnectorConfig config = new ConnectorConfig(
            "redis",
            Map.of("host", "localhost", "username", "app"),
            new ConnectorConfig.SecretReference("redis-secret"),
            Duration.ofSeconds(5));
        ConnectorException error = assertThrows(ConnectorException.class,
            () -> RedisConfig.parse(config, id -> null));
        assertEquals(ConnectorException.ErrorCategory.CONFIGURATION, error.category());
        assertTrue(error.getMessage().contains("unavailable"));
    }

    @Test
    void parsesAllTypesAndComputesBinarySizes() {
        RedisRecord str = RedisRecord.string(
            "k1".getBytes(), new byte[] {0, 1, 2, 3}, 1000L);
        RedisRecord hash = RedisRecord.hash(
            "k2".getBytes(), Map.of("f", new byte[] {9, 8}), -1L);
        RedisRecord list = RedisRecord.list(
            "k3".getBytes(), java.util.List.of(new byte[] {1}, new byte[] {2}), 500L);
        RedisRecord set = RedisRecord.set(
            "k4".getBytes(), java.util.List.of(new byte[] {5}, new byte[] {3}), -1L);
        RedisRecord zset = RedisRecord.zset(
            "k5".getBytes(),
            java.util.List.of(new RedisRecord.ScoredMember(1.5, new byte[] {7})), 250L);

        assertTrue(str.serializedSize() > 4);
        assertTrue(hash.serializedSize() > 3);
        assertTrue(list.serializedSize() > 2);
        assertTrue(set.serializedSize() > 2);
        assertTrue(zset.serializedSize() > Double.BYTES);
        assertEquals(1000L, str.ttlMillis());
        assertEquals(-1L, hash.ttlMillis());
    }

    @Test
    void translatesAuthPermissionAndTimeoutErrors() {
        assertEquals(ConnectorException.ErrorCategory.AUTHENTICATION,
            RedisErrors.translate(
                new io.lettuce.core.RedisCommandExecutionException("WRONGPASS invalid")).category());
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION,
            RedisErrors.translate(
                new io.lettuce.core.RedisCommandExecutionException("NOPERM user denied")).category());
        assertEquals(ConnectorException.ErrorCategory.TIMEOUT,
            RedisErrors.translate(
                new io.lettuce.core.RedisCommandTimeoutException("timeout")).category());
    }
}
