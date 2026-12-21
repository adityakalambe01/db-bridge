package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class SqlServerWriter
    implements ConnectorLifecycle.BoundedWriter<Map<String, Object>> {
    private Connection connection;
    private final String schema;
    private final List<String> columns;
    private final Set<String> columnSet;
    private final String table;
    private boolean closed;

    SqlServerWriter(
        ConnectorConfig config, Function<String, String> secretResolver,
        String namespace, String table, List<String> columns
    ) {
        SqlServerConfig.ConnectionSettings settings =
            SqlServerConfig.settings(config, secretResolver);
        this.schema = (namespace == null || namespace.isBlank())
            ? settings.schema() : namespace.trim();
        if (table == null || table.isBlank()) {
            throw SqlServerConfig.configuration("SQL Server table is required");
        }
        if (columns == null || columns.isEmpty()) {
            throw SqlServerConfig.configuration("SQL Server write columns are required");
        }
        this.columns = List.copyOf(columns);
        columnSet = Set.copyOf(this.columns);
        if (columnSet.size() != this.columns.size()) {
            throw SqlServerConfig.configuration("SQL Server write columns must be unique");
        }
        this.table = table;
        try {
            connection = DriverManager.getConnection(settings.url(), settings.properties());
            connection.setAutoCommit(false);
        } catch (SQLException error) {
            close();
            throw SqlServerErrors.sqlError(error);
        }
    }

    @Override
    public void write(
        List<Map<String, Object>> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (closed) throw dataError("SQLSERVER_WRITER_CLOSED");
        if (records == null) throw dataError("SQLSERVER_NULL_BATCH");
        if (records.size() > limit.maxRecords()) throw dataError("SQLSERVER_BATCH_TOO_LARGE");
        int totalBytes = 0;
        List<SqlServerStreamingValue> streams = new ArrayList<>();
        Set<SqlServerStreamingValue> seenStreams = new HashSet<>();
        for (Map<String, Object> record : records) {
            if (record == null) throw dataError("SQLSERVER_NULL_RECORD");
            if (!record.keySet().equals(columnSet)) {
                throw dataError("SQLSERVER_RECORD_COLUMNS_MISMATCH");
            }
            int recordBytes = 0;
            for (String column : columns) {
                Object value = record.get(column);
                if (value instanceof SqlServerStreamingValue stream) {
                    if (!seenStreams.add(stream)) throw dataError("SQLSERVER_STREAM_REUSED");
                    streams.add(stream);
                } else if (value instanceof InputStream) {
                    throw dataError("SQLSERVER_STREAM_MUST_BE_BOUNDED");
                }
                try {
                    recordBytes = Math.addExact(
                        recordBytes, SqlServerReader.serializedSize(value));
                } catch (ArithmeticException error) {
                    throw dataError("SQLSERVER_BATCH_TOO_LARGE");
                }
            }
            if (recordBytes > limit.maxBytes()) throw dataError("SQLSERVER_BATCH_TOO_LARGE");
            try {
                totalBytes = Math.addExact(totalBytes, recordBytes);
            } catch (ArithmeticException error) {
                throw dataError("SQLSERVER_BATCH_TOO_LARGE");
            }
            if (totalBytes > limit.maxBytes()) throw dataError("SQLSERVER_BATCH_TOO_LARGE");
        }
        SqlServerStreamingValue.ByteBudget streamBudget =
            new SqlServerStreamingValue.ByteBudget(limit.maxBytes() - totalBytes);
        try {
            streams.forEach(stream -> stream.addBudget(streamBudget));
        } catch (IllegalStateException error) {
            throw dataError("SQLSERVER_STREAM_UNAVAILABLE");
        }
        try (PreparedStatement statement = connection.prepareStatement(insertSql())) {
            for (Map<String, Object> record : records) {
                for (int index = 0; index < columns.size(); index++) {
                    Object value = record.get(columns.get(index));
                    if (value instanceof InputStream stream) {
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
            throw SqlServerErrors.sqlError(error);
        }
    }

    @Override
    public void flush() {
        if (closed) throw dataError("SQLSERVER_WRITER_CLOSED");
        try {
            connection.commit();
        } catch (SQLException error) {
            rollbackQuietly();
            throw SqlServerErrors.sqlError(error);
        }
    }

    @Override
    public void cancel() {
        rollbackQuietly();
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        try {
            if (connection != null && !connection.isClosed()) {
                rollbackQuietly();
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
        String names = columns.stream()
            .map(SqlServerIdentifiers::quote)
            .collect(Collectors.joining(", "));
        String placeholders = Collections.nCopies(columns.size(), "?").stream()
            .collect(Collectors.joining(", "));
        return "INSERT INTO " + SqlServerIdentifiers.qualified(schema, table)
            + " (" + names + ") VALUES (" + placeholders + ")";
    }

    private void rollbackQuietly() {
        try {
            if (connection != null && !connection.isClosed()) connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    private static ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false,
            "SQL Server bounded write failed");
    }
}
