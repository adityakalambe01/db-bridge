package com.innodaredevil.dbbridge.engine.connector.sqlite;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class SqliteWriter
    implements ConnectorLifecycle.BoundedWriter<Map<String, Object>> {
    private Connection connection;
    private final List<String> columns;
    private final Set<String> columnSet;
    private final String table;
    private boolean closed;

    SqliteWriter(
        ConnectorConfig config, String namespace, String table, List<String> columns
    ) {
        if (namespace != null && !"main".equals(namespace)) {
            throw SqliteConfig.configuration("SQLite namespace must be 'main'");
        }
        if (columns == null || columns.isEmpty()) {
            throw SqliteConfig.configuration("SQLite write columns are required");
        }
        this.columns = List.copyOf(columns);
        columnSet = Set.copyOf(this.columns);
        if (columnSet.size() != this.columns.size()) {
            throw SqliteConfig.configuration("SQLite write columns must be unique");
        }
        this.table = table;
        try {
            connection = SqliteConfig.open(SqliteConfig.settings(config));
            connection.setAutoCommit(false);
        } catch (SQLException error) {
            close();
            throw SqliteCatalog.sqlError(error);
        }
    }

    @Override
    public void write(
        List<Map<String, Object>> records,
        ConnectorLifecycle.BatchLimit limit
    ) {
        if (closed) throw dataError("SQLITE_WRITER_CLOSED");
        if (records == null) throw dataError("SQLITE_NULL_BATCH");
        if (records.size() > limit.maxRecords()) {
            throw dataError("SQLITE_BATCH_TOO_LARGE");
        }
        int bytes = 0;
        for (Map<String, Object> record : records) {
            if (record == null) throw dataError("SQLITE_NULL_RECORD");
            if (!record.keySet().equals(columnSet)) {
                throw dataError("SQLITE_RECORD_COLUMNS_MISMATCH");
            }
            int recordBytes = 0;
            for (String column : columns) {
                try {
                    recordBytes = Math.addExact(
                        recordBytes, SqliteReader.serializedSize(record.get(column)));
                } catch (ArithmeticException error) {
                    throw dataError("SQLITE_BATCH_TOO_LARGE");
                }
            }
            if (recordBytes > limit.maxBytes()) {
                throw dataError("SQLITE_BATCH_TOO_LARGE");
            }
            try {
                bytes = Math.addExact(bytes, recordBytes);
            } catch (ArithmeticException error) {
                throw dataError("SQLITE_BATCH_TOO_LARGE");
            }
            if (bytes > limit.maxBytes()) throw dataError("SQLITE_BATCH_TOO_LARGE");
        }
        try (PreparedStatement statement = connection.prepareStatement(insertSql())) {
            for (Map<String, Object> record : records) {
                for (int index = 0; index < columns.size(); index++) {
                    statement.setObject(index + 1, record.get(columns.get(index)));
                }
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (SQLException error) {
            rollbackQuietly();
            throw SqliteCatalog.sqlError(error);
        }
    }

    @Override
    public void flush() {
        if (closed) throw dataError("SQLITE_WRITER_CLOSED");
        try {
            connection.commit();
        } catch (SQLException error) {
            rollbackQuietly();
            throw SqliteCatalog.sqlError(error);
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
        String quotedColumns = columns.stream()
            .map(SqliteIdentifiers::quote)
            .collect(Collectors.joining(", "));
        String placeholders = Collections.nCopies(columns.size(), "?").stream()
            .collect(Collectors.joining(", "));
        return "INSERT INTO " + SqliteIdentifiers.qualified(table)
            + " (" + quotedColumns + ") VALUES (" + placeholders + ")";
    }

    private void rollbackQuietly() {
        try {
            if (connection != null && !connection.isClosed()) connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    private ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false,
            "SQLite bounded write failed");
    }
}
