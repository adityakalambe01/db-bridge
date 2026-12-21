package com.innodaredevil.dbbridge.engine.connector.redis;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import io.lettuce.core.KeyScanCursor;
import io.lettuce.core.RedisClient;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.ScoredValue;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.codec.ByteArrayCodec;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class RedisReader
    implements ConnectorLifecycle.BoundedReader<RedisRecord> {
    private final RedisClient client;
    private final StatefulRedisConnection<byte[], byte[]> connection;
    private final RedisCommands<byte[], byte[]> commands;
    private final ScanArgs scanArgs;
    private final Deque<byte[]> keyBuffer = new ArrayDeque<>();
    private ScanCursor cursor = ScanCursor.INITIAL;
    private boolean scanFinished;
    private RedisRecord pendingRecord;
    private boolean closed;

    RedisReader(ConnectorConfig config, Function<String, String> secretResolver) {
        RedisConfig.Settings settings = RedisConfig.parse(config, secretResolver);
        this.scanArgs = ScanArgs.Builder
            .matches(settings.keyPattern())
            .limit(settings.scanCount());
        this.client = RedisConfig.createClient(settings);
        try {
            this.connection = client.connect(ByteArrayCodec.INSTANCE);
            this.commands = connection.sync();
        } catch (RuntimeException error) {
            close();
            throw RedisErrors.translate(error);
        }
    }

    @Override
    public List<RedisRecord> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw RedisErrors.dataError("REDIS_READER_CLOSED", "Redis reader is closed");
        if (limit == null) throw RedisErrors.dataError("REDIS_NULL_BATCH_LIMIT", "Batch limit is required");
        List<RedisRecord> batch = new ArrayList<>();
        int totalBytes = 0;
        try {
            while (batch.size() < limit.maxRecords()) {
                RedisRecord record = pendingRecord;
                if (record != null) {
                    pendingRecord = null;
                } else {
                    record = nextRecord();
                    if (record == null) break;
                }
                int size = record.serializedSize();
                if (size > limit.maxBytes()) {
                    throw RedisErrors.dataError("REDIS_RECORD_TOO_LARGE",
                        "Redis record exceeds batch byte limit");
                }
                if (size > limit.maxBytes() - totalBytes) {
                    pendingRecord = record;
                    break;
                }
                totalBytes = Math.addExact(totalBytes, size);
                batch.add(record);
            }
            return List.copyOf(batch);
        } catch (ConnectorException error) {
            throw error;
        } catch (ArithmeticException error) {
            throw RedisErrors.dataError("REDIS_BATCH_TOO_LARGE", "Batch byte size overflowed");
        } catch (RuntimeException error) {
            close();
            throw RedisErrors.translate(error);
        }
    }

    private RedisRecord nextRecord() {
        while (true) {
            if (keyBuffer.isEmpty()) {
                if (scanFinished) return null;
                KeyScanCursor<byte[]> page = commands.scan(cursor, scanArgs);
                keyBuffer.addAll(page.getKeys());
                if (page.isFinished()) {
                    scanFinished = true;
                } else {
                    cursor = ScanCursor.of(page.getCursor());
                }
                if (keyBuffer.isEmpty()) {
                    continue;
                }
            }
            byte[] key = keyBuffer.removeFirst();
            RedisRecord record = readKey(key);
            if (record != null) return record;
        }
    }

    private RedisRecord readKey(byte[] key) {
        String type = commands.type(key);
        if (type == null || "none".equals(type)) return null;
        long ttlMillis = commands.pttl(key);
        return switch (type) {
            case "string" -> {
                byte[] value = commands.get(key);
                yield value == null ? null : RedisRecord.string(key, value, ttlMillis);
            }
            case "hash" -> {
                Map<byte[], byte[]> raw = commands.hgetall(key);
                Map<String, byte[]> fields = new LinkedHashMap<>();
                for (Map.Entry<byte[], byte[]> entry : raw.entrySet()) {
                    fields.put(new String(entry.getKey(), StandardCharsets.UTF_8),
                        entry.getValue());
                }
                yield RedisRecord.hash(key, fields, ttlMillis);
            }
            case "list" -> RedisRecord.list(key, commands.lrange(key, 0, -1), ttlMillis);
            case "set" -> {
                Set<byte[]> members = commands.smembers(key);
                yield RedisRecord.set(key, new ArrayList<>(members), ttlMillis);
            }
            case "zset" -> {
                List<ScoredValue<byte[]>> values = commands.zrangeWithScores(key, 0, -1);
                List<RedisRecord.ScoredMember> scored = new ArrayList<>(values.size());
                for (ScoredValue<byte[]> item : values) {
                    scored.add(new RedisRecord.ScoredMember(item.getScore(), item.getValue()));
                }
                yield RedisRecord.zset(key, scored, ttlMillis);
            }
            default -> throw RedisErrors.unsupported(
                "REDIS_UNSUPPORTED_TYPE", "Unsupported Redis key type: " + type);
        };
    }

    @Override
    public void cancel() {
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        try {
            if (connection != null) connection.close();
        } finally {
            client.shutdown();
        }
    }

    public boolean isClosed() {
        return closed;
    }
}
