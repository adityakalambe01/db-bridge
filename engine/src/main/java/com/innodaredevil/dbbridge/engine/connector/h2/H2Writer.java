package com.innodaredevil.dbbridge.engine.connector.h2;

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

public final class H2Writer
    implements ConnectorLifecycle.BoundedWriter<Map<String, Object>> {
    private Connection connection;
    private final String schema;
    private final String table;
    private final List<String> columns;
    private final Set<String> columnSet;
    private boolean closed;

    H2Writer(ConnectorConfig config, String schema, String table, List<String> columns) {
        if (table == null || table.isBlank()) {
            throw H2Config.configuration("H2 table is required");
        }
        if (columns == null || columns.isEmpty()) {
            throw H2Config.configuration("H2 write columns are required");
        }
        this.schema = (schema == null || schema.isBlank()) ? "PUBLIC" : schema;
        this.table = table;
        this.columns = List.copyOf(columns);
        this.columnSet = Set.copyOf(this.columns);
        if (columnSet.size() != this.columns.size()) {
            throw H2Config.configuration("H2 write columns must be unique");
        }
        H2Config.ConnectionSettings settings = H2Config.settings(config);
        if (settings.readOnly()) {
            throw H2Config.configuration("Cannot open H2 writer in read-only mode");
        }
        try {
            connection = H2Config.open(settings);
        } catch (SQLException error) {
            close();
            throw H2Catalog.sqlError(error);
        }
    }

    @Override
    public void write(List<Map<String, Object>> records, ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw dataError("H2_WRITER_CLOSED");
        if (records == null) throw dataError("H2_NULL_BATCH");
        if (records.size() > limit.maxRecords()) throw dataError("H2_BATCH_TOO_LARGE");
        int bytes = 0;
        for (Map<String, Object> record : records) {
            if (record == null) throw dataError("H2_NULL_RECORD");
            if (!record.keySet().equals(columnSet)) {
                throw dataError("H2_RECORD_COLUMNS_MISMATCH");
            }
            int rowBytes = 0;
            for (String column : columns) {
                rowBytes = Math.addExact(rowBytes, H2Reader.serializedSize(record.get(column)));
            }
            if (rowBytes > limit.maxBytes()) throw dataError("H2_BATCH_TOO_LARGE");
            bytes = Math.addExact(bytes, rowBytes);
            if (bytes > limit.maxBytes()) throw dataError("H2_BATCH_TOO_LARGE");
        }
        try (PreparedStatement statement = connection.prepareStatement(insertSql())) {
            for (Map<String, Object> record : records) {
                for (int i = 0; i < columns.size(); i++) {
                    statement.setObject(i + 1, record.get(columns.get(i)));
                }
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (SQLException error) {
            rollbackQuietly();
            throw H2Catalog.sqlError(error);
        }
    }

    @Override
    public void flush() {
        if (closed) throw dataError("H2_WRITER_CLOSED");
        try {
            connection.commit();
        } catch (SQLException error) {
            rollbackQuietly();
            throw H2Catalog.sqlError(error);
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

    private String insertSql() {
        String quotedCols = columns.stream()
            .map(H2Identifiers::quote)
            .collect(Collectors.joining(", "));
        String placeholders = Collections.nCopies(columns.size(), "?").stream()
            .collect(Collectors.joining(", "));
        return "INSERT INTO " + H2Identifiers.qualified(schema, table)
            + " (" + quotedCols + ") VALUES (" + placeholders + ")";
    }

    private void rollbackQuietly() {
        try {
            if (connection != null && !connection.isClosed()) connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    private ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, "H2 bounded write failed");
    }
}
