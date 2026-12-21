package com.innodaredevil.dbbridge.engine.connector.redis;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import io.lettuce.core.KeyScanCursor;
import io.lettuce.core.RedisClient;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.codec.ByteArrayCodec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class RedisCatalog {
    static final int DISCOVERY_SAMPLE_LIMIT = 500;
    static final List<String> LIMITATIONS = List.of(
        "Atomic collection overwrite uses a temporary staging key + RENAME; standalone Redis is supported (Redis Cluster requires matching hash tags).",
        "SCAN cursor iteration is non-atomic and may return duplicate or skipped keys under concurrent writes.",
        "Redis SCAN cursors are not durable checkpoints across topology changes or server restarts.",
        "Discovery uses bounded SCAN sampling (never unbounded KEYS).",
        "Supported types: string, hash, list, set, zset; unsupported types fail explicitly.");

    private RedisCatalog() {}

    static RedisDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        RedisConfig.Settings settings = RedisConfig.parse(config, secretResolver);
        RedisClient client = RedisConfig.createClient(settings);
        try (StatefulRedisConnection<byte[], byte[]> connection =
                client.connect(ByteArrayCodec.INSTANCE)) {
            RedisCommands<byte[], byte[]> commands = connection.sync();
            Map<String, String> keyspaceInfo = readKeyspaceInfo(commands);
            Map<String, Long> typeCounts = new LinkedHashMap<>();
            long sampled = 0;
            ScanCursor cursor = ScanCursor.INITIAL;
            ScanArgs args = ScanArgs.Builder
                .matches(settings.keyPattern())
                .limit(settings.scanCount());
            while (sampled < DISCOVERY_SAMPLE_LIMIT) {
                KeyScanCursor<byte[]> page = commands.scan(cursor, args);
                for (byte[] key : page.getKeys()) {
                    String type = commands.type(key);
                    typeCounts.merge(type, 1L, Long::sum);
                    sampled++;
                    if (sampled >= DISCOVERY_SAMPLE_LIMIT) break;
                }
                if (page.isFinished()) break;
                cursor = ScanCursor.of(page.getCursor());
            }
            return new RedisDiscovery(
                settings.database(), settings.keyPattern(),
                sampled, typeCounts, keyspaceInfo, LIMITATIONS);
        } catch (RuntimeException error) {
            throw RedisErrors.translate(error);
        } finally {
            client.shutdown();
        }
    }

    private static Map<String, String> readKeyspaceInfo(
        RedisCommands<byte[], byte[]> commands
    ) {
        Map<String, String> info = new LinkedHashMap<>();
        try {
            String raw = commands.info("keyspace");
            if (raw == null) return info;
            for (String line : raw.split("\\r?\\n")) {
                if (line.isBlank() || line.startsWith("#")) continue;
                int sep = line.indexOf(':');
                if (sep > 0) {
                    info.put(line.substring(0, sep).trim(),
                        line.substring(sep + 1).trim());
                }
            }
        } catch (RuntimeException ignored) {
            info.put("keyspace", "unavailable");
        }
        return info;
    }
}
