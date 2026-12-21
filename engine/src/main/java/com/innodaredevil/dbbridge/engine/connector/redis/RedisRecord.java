package com.innodaredevil.dbbridge.engine.connector.redis;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class RedisRecord {
    public enum DataType {
        STRING,
        HASH,
        LIST,
        SET,
        ZSET
    }

    public record ScoredMember(double score, byte[] member) {
        public ScoredMember {
            if (member == null) {
                throw RedisErrors.dataError("REDIS_NULL_MEMBER", "ZSET member is null");
            }
            member = member.clone();
        }

        @Override
        public byte[] member() {
            return member.clone();
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ScoredMember that)) return false;
            return Double.compare(score, that.score) == 0
                && Arrays.equals(member, that.member);
        }

        @Override
        public int hashCode() {
            return 31 * Double.hashCode(score) + Arrays.hashCode(member);
        }
    }

    private final byte[] key;
    private final DataType type;
    private final byte[] stringValue;
    private final Map<String, byte[]> hashValue;
    private final List<byte[]> listValue;
    private final List<ScoredMember> zsetValue;
    private final long ttlMillis;

    private RedisRecord(
        byte[] key, DataType type, byte[] stringValue,
        Map<String, byte[]> hashValue, List<byte[]> listValue,
        List<ScoredMember> zsetValue, long ttlMillis
    ) {
        if (key == null || key.length == 0) {
            throw RedisErrors.dataError("REDIS_EMPTY_KEY", "Redis key must not be empty");
        }
        this.key = key.clone();
        this.type = Objects.requireNonNull(type, "type");
        this.stringValue = stringValue == null ? null : stringValue.clone();
        this.hashValue = hashValue;
        this.listValue = listValue;
        this.zsetValue = zsetValue;
        this.ttlMillis = ttlMillis < 0 ? -1L : ttlMillis;
    }

    public static RedisRecord string(byte[] key, byte[] value, long ttlMillis) {
        if (value == null) {
            throw RedisErrors.dataError("REDIS_NULL_VALUE", "STRING value is null");
        }
        return new RedisRecord(key, DataType.STRING, value, null, null, null, ttlMillis);
    }

    public static RedisRecord hash(byte[] key, Map<String, byte[]> fields, long ttlMillis) {
        Map<String, byte[]> copy = new LinkedHashMap<>();
        for (Map.Entry<String, byte[]> entry : fields.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().clone());
        }
        return new RedisRecord(key, DataType.HASH, null, copy, null, null, ttlMillis);
    }

    public static RedisRecord list(byte[] key, List<byte[]> items, long ttlMillis) {
        List<byte[]> copy = new ArrayList<>(items.size());
        for (byte[] item : items) {
            copy.add(item.clone());
        }
        return new RedisRecord(key, DataType.LIST, null, null, copy, null, ttlMillis);
    }

    public static RedisRecord set(byte[] key, List<byte[]> members, long ttlMillis) {
        List<byte[]> copy = new ArrayList<>(members.size());
        for (byte[] member : members) {
            copy.add(member.clone());
        }
        copy.sort(Arrays::compareUnsigned);
        return new RedisRecord(key, DataType.SET, null, null, copy, null, ttlMillis);
    }

    public static RedisRecord zset(byte[] key, List<ScoredMember> members, long ttlMillis) {
        return new RedisRecord(key, DataType.ZSET, null, null, null,
            List.copyOf(members), ttlMillis);
    }

    public byte[] key() {
        return key.clone();
    }

    public String keyUtf8() {
        return new String(key, StandardCharsets.UTF_8);
    }

    public String keyBase64() {
        return Base64.getEncoder().encodeToString(key);
    }

    public DataType type() {
        return type;
    }

    public byte[] stringValue() {
        return stringValue == null ? null : stringValue.clone();
    }

    public Map<String, byte[]> hashValue() {
        if (hashValue == null) return Map.of();
        Map<String, byte[]> copy = new LinkedHashMap<>();
        hashValue.forEach((field, value) -> copy.put(field, value.clone()));
        return copy;
    }

    public List<byte[]> listOrSetValue() {
        if (listValue == null) return List.of();
        List<byte[]> copy = new ArrayList<>(listValue.size());
        for (byte[] item : listValue) {
            copy.add(item.clone());
        }
        return copy;
    }

    public List<ScoredMember> zsetValue() {
        return zsetValue == null ? List.of() : zsetValue;
    }

    public long ttlMillis() {
        return ttlMillis;
    }

    public int serializedSize() {
        long size = key.length + 12L; // key + type/ttl metadata overhead
        switch (type) {
            case STRING -> size += stringValue.length;
            case HASH -> {
                for (Map.Entry<String, byte[]> entry : hashValue.entrySet()) {
                    size += entry.getKey().getBytes(StandardCharsets.UTF_8).length;
                    size += entry.getValue().length;
                }
            }
            case LIST, SET -> {
                for (byte[] item : listValue) {
                    size += item.length;
                }
            }
            case ZSET -> {
                for (ScoredMember member : zsetValue) {
                    size += Double.BYTES + member.member().length;
                }
            }
        }
        return size > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) size;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof RedisRecord that)) return false;
        if (type != that.type || ttlMillis != that.ttlMillis
            || !Arrays.equals(key, that.key)) {
            return false;
        }
        return switch (type) {
            case STRING -> Arrays.equals(stringValue, that.stringValue);
            case HASH -> mapsEqual(hashValue, that.hashValue);
            case LIST, SET -> byteListsEqual(listValue, that.listValue);
            case ZSET -> Objects.equals(zsetValue, that.zsetValue);
        };
    }

    @Override
    public int hashCode() {
        return Objects.hash(Arrays.hashCode(key), type, ttlMillis);
    }

    private static boolean mapsEqual(Map<String, byte[]> a, Map<String, byte[]> b) {
        if (a.size() != b.size()) return false;
        for (Map.Entry<String, byte[]> entry : a.entrySet()) {
            byte[] other = b.get(entry.getKey());
            if (other == null || !Arrays.equals(entry.getValue(), other)) return false;
        }
        return true;
    }

    private static boolean byteListsEqual(List<byte[]> a, List<byte[]> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!Arrays.equals(a.get(i), b.get(i))) return false;
        }
        return true;
    }

    static ByteBuffer wrapKey(byte[] key) {
        return ByteBuffer.wrap(key);
    }
}
