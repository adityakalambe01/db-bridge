package com.innodaredevil.dbbridge.engine.connector.postgresql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class PostgreSqlWriter
    implements ConnectorLifecycle.BoundedWriter<Map<String, Object>> {
    private Connection connection;
    private final List<String> columns;
    private final Set<String> columnSet;
    private final String namespace;
    private final String table;
    private boolean closed;

    PostgreSqlWriter(
        ConnectorConfig config,
        Function<String, String> secretResolver,
        String namespace,
        String table,
        List<String> columns
    ) {
        if (columns == null || columns.isEmpty()) {
            throw PostgreSqlConfig.configuration("PostgreSQL write columns are required");
        }
        this.columns = List.copyOf(columns);
        columnSet = Set.copyOf(this.columns);
        if (columnSet.size() != this.columns.size()) {
            throw PostgreSqlConfig.configuration("PostgreSQL write columns must be unique");
        }
        this.namespace = namespace;
        this.table = table;
        PostgreSqlConfig.ConnectionSettings settings =
            PostgreSqlConfig.settings(config, secretResolver);
        try {
            connection = DriverManager.getConnection(
                settings.url(), settings.properties());
            connection.setAutoCommit(false);
        } catch (SQLException error) {
            close();
            throw PostgreSqlCatalog.sqlError(error);
        }
    }

    @Override
    public void write(
        List<Map<String, Object>> records,
        ConnectorLifecycle.BatchLimit limit
    ) {
        if (closed) {
            throw dataError("POSTGRES_WRITER_CLOSED");
        }
        if (records == null) {
            throw dataError("POSTGRES_NULL_BATCH");
        }
        if (records.size() > limit.maxRecords()) {
            throw dataError("POSTGRES_BATCH_TOO_LARGE");
        }
        int bytes = 0;
        List<PostgreSqlStreamingValue> streams = new ArrayList<>();
        Set<PostgreSqlStreamingValue> seenStreams = new HashSet<>();
        for (Map<String, Object> record : records) {
            if (record == null) {
                throw dataError("POSTGRES_NULL_RECORD");
            }
            if (!record.keySet().equals(columnSet)) {
                throw dataError("POSTGRES_RECORD_COLUMNS_MISMATCH");
            }
            int recordBytes = 0;
            for (String column : columns) {
                Object value = record.get(column);
                if (value instanceof PostgreSqlStreamingValue stream) {
                    if (!seenStreams.add(stream)) {
                        throw dataError("POSTGRES_STREAM_REUSED");
                    }
                    streams.add(stream);
                }
                try {
                    recordBytes = Math.addExact(
                        recordBytes, PostgreSqlReader.serializedSize(value));
                } catch (ArithmeticException error) {
                    throw dataError("POSTGRES_BATCH_TOO_LARGE");
                }
            }
            try {
                bytes = Math.addExact(bytes, recordBytes);
            } catch (ArithmeticException error) {
                throw dataError("POSTGRES_BATCH_TOO_LARGE");
            }
            if (recordBytes > limit.maxBytes() || bytes > limit.maxBytes()) {
                throw dataError("POSTGRES_BATCH_TOO_LARGE");
            }
        }
        PostgreSqlStreamingValue.ByteBudget streamBudget =
            new PostgreSqlStreamingValue.ByteBudget(limit.maxBytes() - bytes);
        try {
            streams.forEach(stream -> stream.addBudget(streamBudget));
        } catch (IllegalStateException error) {
            throw dataError("POSTGRES_STREAM_UNAVAILABLE");
        }
        try (PreparedStatement statement = connection.prepareStatement(insertSql())) {
            for (Map<String, Object> record : records) {
                for (int index = 0; index < columns.size(); index++) {
                    Object value = record.get(columns.get(index));
                    if (value instanceof PostgreSqlStreamingValue stream) {
                        statement.setBinaryStream(index + 1, stream);
                    } else {
                        statement.setObject(index + 1, value);
                    }
                }
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (SQLException error) {
            rollbackQuietly();
            throw PostgreSqlCatalog.sqlError(error);
        }
    }

    @Override
    public void flush() {
        if (closed) {
            throw dataError("POSTGRES_WRITER_CLOSED");
        }
        try {
            connection.commit();
        } catch (SQLException error) {
            rollbackQuietly();
            throw PostgreSqlCatalog.sqlError(error);
        }
    }

    @Override
    public void cancel() {
        rollbackQuietly();
        close();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        try {
            if (connection != null && !connection.isClosed()) {
                try {
                    connection.rollback();
                } catch (SQLException ignored) {
                }
                connection.close();
            }
        } catch (SQLException ignored) {
        } finally {
            closed = true;
        }
    }

    public boolean isClosed() {
        return closed;
    }

    private String insertSql() {
        String quotedColumns = columns.stream()
            .map(PostgreSqlIdentifiers::quote)
            .collect(java.util.stream.Collectors.joining(", "));
        String placeholders = java.util.Collections.nCopies(columns.size(), "?")
            .stream().collect(java.util.stream.Collectors.joining(", "));
        return "INSERT INTO " + PostgreSqlIdentifiers.qualified(namespace, table)
            + " (" + quotedColumns + ") VALUES (" + placeholders + ")";
    }

    private void rollbackQuietly() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.rollback();
            }
        } catch (SQLException ignored) {
        }
    }

    private ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA,
            code,
            false,
            "PostgreSQL bounded write failed");
    }
}
