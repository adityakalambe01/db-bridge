package com.innodaredevil.dbbridge.engine.connector.postgresql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class PostgreSqlReader
    implements ConnectorLifecycle.BoundedReader<Map<String, Object>> {
    private final PostgreSqlReadCursor cursor;
    private Map<String, Object> pendingRow;
    private volatile List<PostgreSqlStreamingValue> activeStreams = List.of();

    PostgreSqlReader(
        ConnectorConfig config,
        Function<String, String> secretResolver,
        String namespace,
        String table
    ) {
        cursor = new PostgreSqlReadCursor(
            PostgreSqlConfig.settings(config, secretResolver), namespace, table);
    }

    @Override
    public List<Map<String, Object>> readBatch(
        ConnectorLifecycle.BatchLimit limit
    ) {
        if (cursor.isClosed()) {
            throw dataError("POSTGRES_READER_CLOSED");
        }
        if (activeStreams.stream().anyMatch(stream -> !stream.isFullyConsumed())) {
            throw dataError("POSTGRES_STREAM_NOT_CONSUMED");
        }
        activeStreams = List.of();
        List<Map<String, Object>> batch = new ArrayList<>();
        int bytes = 0;
        while (batch.size() < limit.maxRecords()) {
            Map<String, Object> row = pendingRow;
            int rowBytes;
            if (row != null) {
                pendingRow = null;
                rowBytes = checkedRowSize(row);
            } else {
                if (!cursor.next()) {
                    break;
                }
                row = cursor.readCurrentRow();
                rowBytes = checkedRowSize(row);
            }
            if (rowBytes > limit.maxBytes()) {
                streamingValues(row).forEach(PostgreSqlReader::closeQuietly);
                close();
                throw dataError("POSTGRES_RECORD_TOO_LARGE");
            }
            int batchBytes;
            try {
                batchBytes = Math.addExact(bytes, rowBytes);
            } catch (ArithmeticException error) {
                streamingValues(row).forEach(PostgreSqlReader::closeQuietly);
                close();
                throw dataError("POSTGRES_BATCH_TOO_LARGE");
            }
            if (batchBytes > limit.maxBytes()) {
                pendingRow = row;
                break;
            }
            List<PostgreSqlStreamingValue> streams = streamingValues(row);
            if (!streams.isEmpty()) {
                PostgreSqlStreamingValue.ByteBudget budget =
                    new PostgreSqlStreamingValue.ByteBudget(limit.maxBytes() - batchBytes);
                streams.forEach(stream -> stream.addBudget(budget));
                activeStreams = streams;
                if (cursor.isClosed()) {
                    streams.forEach(PostgreSqlReader::closeQuietly);
                    throw dataError("POSTGRES_READ_CANCELLED");
                }
            }
            bytes = batchBytes;
            batch.add(row);
            if (!streams.isEmpty()) {
                break;
            }
        }
        if (cursor.isClosed()) {
            throw dataError("POSTGRES_READ_CANCELLED");
        }
        return List.copyOf(batch);
    }

    static int serializedSize(Object value) {
        if (value instanceof PostgreSqlStreamingValue) {
            return 0;
        }
        if (value == null) {
            return 4;
        }
        if (value instanceof byte[] bytes) {
            return bytes.length;
        }
        if (value instanceof java.sql.Array array) {
            return array.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        }
        return value.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    }

    private static List<PostgreSqlStreamingValue> streamingValues(
        Map<String, Object> row
    ) {
        return row.values().stream()
            .filter(PostgreSqlStreamingValue.class::isInstance)
            .map(PostgreSqlStreamingValue.class::cast)
            .toList();
    }

    @Override
    public void cancel() {
        cursor.cancel();
        close();
    }

    @Override
    public void close() {
        cursor.close();
        streamingValues(pendingRow == null ? Map.of() : pendingRow)
            .forEach(PostgreSqlReader::closeQuietly);
        activeStreams.forEach(PostgreSqlReader::closeQuietly);
        pendingRow = null;
        activeStreams = List.of();
    }

    private static void closeQuietly(PostgreSqlStreamingValue stream) {
        try {
            stream.close();
        } catch (java.io.IOException ignored) {
        }
    }

    private static int rowSize(Map<String, Object> row) {
        int bytes = 0;
        for (Object value : row.values()) {
            try {
                bytes = Math.addExact(bytes, serializedSize(value));
            } catch (ArithmeticException error) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.DATA,
                    "POSTGRES_RECORD_TOO_LARGE",
                    false,
                    "PostgreSQL record exceeded the serialized size limit");
            }
        }
        return bytes;
    }

    private int checkedRowSize(Map<String, Object> row) {
        try {
            return rowSize(row);
        } catch (ConnectorException error) {
            streamingValues(row).forEach(PostgreSqlReader::closeQuietly);
            close();
            throw error;
        }
    }

    public boolean isClosed() {
        return cursor.isClosed();
    }

    private ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA,
            code,
            false,
            "PostgreSQL bounded read failed");
    }
}
