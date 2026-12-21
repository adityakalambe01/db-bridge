package com.innodaredevil.dbbridge.engine.connector.redis;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import io.lettuce.core.RedisClient;
import io.lettuce.core.ScoredValue;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.codec.ByteArrayCodec;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

public final class RedisWriter
    implements ConnectorLifecycle.BoundedWriter<RedisRecord> {
    private final RedisClient client;
    private final StatefulRedisConnection<byte[], byte[]> connection;
    private final RedisCommands<byte[], byte[]> commands;
    private final RedisConfig.OverwritePolicy overwritePolicy;
    private final RedisConfig.TtlPolicy ttlPolicy;
    private boolean closed;

    RedisWriter(ConnectorConfig config, Function<String, String> secretResolver) {
        RedisConfig.Settings settings = RedisConfig.parse(config, secretResolver);
        this.overwritePolicy = settings.overwritePolicy();
        this.ttlPolicy = settings.ttlPolicy();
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
    public void write(List<RedisRecord> records, ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw RedisErrors.dataError("REDIS_WRITER_CLOSED", "Redis writer is closed");
        if (records == null) throw RedisErrors.dataError("REDIS_NULL_BATCH", "Batch is required");
        if (limit == null) throw RedisErrors.dataError("REDIS_NULL_BATCH_LIMIT", "Batch limit is required");
        if (records.isEmpty()) return;
        validateBatch(records, limit);
        List<String> failedKeys = new ArrayList<>();
        ConnectorException firstError = null;
        for (RedisRecord record : records) {
            try {
                writeRecord(record);
            } catch (RuntimeException error) {
                if (firstError == null) {
                    firstError = RedisErrors.translate(error);
                }
                failedKeys.add(record.keyUtf8());
            }
        }
        if (!failedKeys.isEmpty()) {
            throw new ConnectorException(
                firstError.category(),
                "REDIS_PARTIAL_WRITE",
                firstError.retryable(),
                "Redis write failed for " + failedKeys.size() + " key(s)",
                firstError);
        }
    }

    private void validateBatch(
        List<RedisRecord> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (records.size() > limit.maxRecords()) {
            throw RedisErrors.dataError("REDIS_BATCH_TOO_LARGE",
                "Redis batch exceeds maximum record count");
        }
        int totalBytes = 0;
        for (RedisRecord record : records) {
            if (record == null) {
                throw RedisErrors.dataError("REDIS_NULL_RECORD", "Redis record must not be null");
            }
            int size = record.serializedSize();
            if (size > limit.maxBytes()) {
                throw RedisErrors.dataError("REDIS_RECORD_TOO_LARGE",
                    "Redis record exceeds batch byte limit");
            }
            try {
                totalBytes = Math.addExact(totalBytes, size);
            } catch (ArithmeticException error) {
                throw RedisErrors.dataError("REDIS_BATCH_TOO_LARGE",
                    "Redis batch byte size overflowed");
            }
            if (totalBytes > limit.maxBytes()) {
                throw RedisErrors.dataError("REDIS_BATCH_TOO_LARGE",
                    "Redis batch exceeds maximum byte limit");
            }
        }
    }

    private void writeRecord(RedisRecord record) {
        if (ttlPolicy == RedisConfig.TtlPolicy.PRESERVE && record.ttlMillis() == 0) {
            return;
        }
        byte[] key = record.key();
        if (record.type() == RedisRecord.DataType.STRING) {
            writeString(key, record);
            return;
        }
        if (overwritePolicy != RedisConfig.OverwritePolicy.OVERWRITE
            && commands.exists(key) > 0) {
            if (overwritePolicy == RedisConfig.OverwritePolicy.SKIP_EXISTING) return;
            throw RedisErrors.dataError("REDIS_KEY_CONFLICT", "Target Redis key already exists");
        }
        if (overwritePolicy == RedisConfig.OverwritePolicy.OVERWRITE) {
            writeCollectionAtomically(key, record);
        } else {
            populateCollection(key, record);
            applyTtl(key, record);
        }
    }

    private void writeString(byte[] key, RedisRecord record) {
        SetArgs args = new SetArgs();
        if (overwritePolicy != RedisConfig.OverwritePolicy.OVERWRITE) {
            args.nx();
        }
        if (ttlPolicy == RedisConfig.TtlPolicy.PRESERVE && record.ttlMillis() > 0) {
            args.px(record.ttlMillis());
        }
        String result = commands.set(key, record.stringValue(), args);
        if (result == null && overwritePolicy == RedisConfig.OverwritePolicy.FAIL_ON_CONFLICT) {
            throw RedisErrors.dataError("REDIS_KEY_CONFLICT", "Target Redis key already exists");
        }
    }

    private void writeCollectionAtomically(byte[] key, RedisRecord record) {
        byte[] tempKey = ("__dbbridge_tmp:" + UUID.randomUUID() + ":")
            .getBytes(StandardCharsets.UTF_8);
        byte[] staging = new byte[tempKey.length + key.length];
        System.arraycopy(tempKey, 0, staging, 0, tempKey.length);
        System.arraycopy(key, 0, staging, tempKey.length, key.length);
        try {
            if (!populateCollection(staging, record)) {
                commands.del(key);
                return;
            }
            applyTtl(staging, record);
            commands.rename(staging, key);
        } catch (RuntimeException error) {
            commands.del(staging);
            throw error;
        }
    }

    private boolean populateCollection(byte[] targetKey, RedisRecord record) {
        return switch (record.type()) {
            case HASH -> {
                Map<byte[], byte[]> fields = new LinkedHashMap<>();
                record.hashValue().forEach((field, value) ->
                    fields.put(field.getBytes(StandardCharsets.UTF_8), value));
                if (fields.isEmpty()) yield false;
                commands.hset(targetKey, fields);
                yield true;
            }
            case LIST -> {
                List<byte[]> items = record.listOrSetValue();
                if (items.isEmpty()) yield false;
                commands.rpush(targetKey, items.toArray(byte[][]::new));
                yield true;
            }
            case SET -> {
                List<byte[]> members = record.listOrSetValue();
                if (members.isEmpty()) yield false;
                commands.sadd(targetKey, members.toArray(byte[][]::new));
                yield true;
            }
            case ZSET -> {
                List<RedisRecord.ScoredMember> scored = record.zsetValue();
                if (scored.isEmpty()) yield false;
                @SuppressWarnings("unchecked")
                ScoredValue<byte[]>[] array = new ScoredValue[scored.size()];
                for (int i = 0; i < scored.size(); i++) {
                    RedisRecord.ScoredMember item = scored.get(i);
                    array[i] = ScoredValue.just(item.score(), item.member());
                }
                commands.zadd(targetKey, array);
                yield true;
            }
            case STRING -> false;
        };
    }

    private void applyTtl(byte[] key, RedisRecord record) {
        if (ttlPolicy == RedisConfig.TtlPolicy.PRESERVE && record.ttlMillis() > 0) {
            commands.pexpire(key, record.ttlMillis());
        }
    }

    @Override
    public void flush() {
        if (closed) throw RedisErrors.dataError("REDIS_WRITER_CLOSED", "Redis writer is closed");
        try {
            commands.ping();
        } catch (RuntimeException error) {
            throw RedisErrors.translate(error);
        }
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
