package com.innodaredevil.dbbridge.engine.connector.cassandra;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public record CassandraRow(
    Map<String, Object> columns,
    int ttlSeconds
) {
    public CassandraRow {
        if (columns == null || columns.isEmpty()) {
            throw CassandraErrors.dataError("CASSANDRA_EMPTY_ROW",
                "Cassandra row must contain at least one column");
        }
        if (ttlSeconds < 0) {
            throw CassandraErrors.dataError("CASSANDRA_NEGATIVE_TTL",
                "Cassandra row ttlSeconds must not be negative");
        }
        columns = new LinkedHashMap<>(columns);
    }

    public int serializedSize() {
        long size = 8L;
        for (Map.Entry<String, Object> entry : columns.entrySet()) {
            size += entry.getKey().getBytes(StandardCharsets.UTF_8).length;
            size += estimateValueBytes(entry.getValue());
        }
        return size > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) size;
    }

    private static long estimateValueBytes(Object value) {
        if (value == null) return 4L;
        if (value instanceof String text) return text.getBytes(StandardCharsets.UTF_8).length;
        if (value instanceof byte[] bytes) return bytes.length;
        if (value instanceof ByteBuffer buffer) return buffer.remaining();
        if (value instanceof Number || value instanceof Boolean) return 16L;
        return value.toString().getBytes(StandardCharsets.UTF_8).length;
    }
}
