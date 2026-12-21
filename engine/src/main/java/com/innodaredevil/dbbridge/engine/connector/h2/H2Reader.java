package com.innodaredevil.dbbridge.engine.connector.h2;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class H2Reader
    implements ConnectorLifecycle.BoundedReader<Map<String, Object>> {
    private final H2Config.ConnectionSettings settings;
    private final String schema;
    private final String table;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet resultSet;
    private List<String> columns;
    private Map<String, Object> pendingRow;
    private boolean closed;

    H2Reader(ConnectorConfig config, String schema, String table) {
        if (table == null || table.isBlank()) {
            throw H2Config.configuration("H2 table is required");
        }
        this.settings = H2Config.settings(config);
        this.schema = (schema == null || schema.isBlank()) ? "PUBLIC" : schema;
        this.table = table;
    }

    @Override
    public List<Map<String, Object>> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw dataError("H2_READER_CLOSED");
        ensureStarted();
        List<Map<String, Object>> batch = new ArrayList<>();
        int bytes = 0;
        while (batch.size() < limit.maxRecords()) {
            Map<String, Object> row = pendingRow;
            if (row == null) {
                try {
                    if (!resultSet.next()) break;
                    row = readRow();
                } catch (SQLException error) {
                    close();
                    throw H2Catalog.sqlError(error);
                }
            } else {
                pendingRow = null;
            }
            int rowBytes = checkedRowSize(row);
            if (rowBytes > limit.maxBytes()) {
                close();
                throw dataError("H2_RECORD_TOO_LARGE");
            }
            int batchBytes;
            try {
                batchBytes = Math.addExact(bytes, rowBytes);
            } catch (ArithmeticException error) {
                close();
                throw dataError("H2_BATCH_TOO_LARGE");
            }
            if (batchBytes > limit.maxBytes()) {
                pendingRow = row;
                break;
            }
            bytes = batchBytes;
            batch.add(row);
        }
        return List.copyOf(batch);
    }

    private void ensureStarted() {
        if (resultSet != null) return;
        try {
            connection = H2Config.open(settings);
            statement = connection.prepareStatement(
                "SELECT * FROM " + H2Identifiers.qualified(schema, table));
            resultSet = statement.executeQuery();
            ResultSetMetaData meta = resultSet.getMetaData();
            List<String> names = new ArrayList<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                names.add(meta.getColumnLabel(i));
            }
            columns = List.copyOf(names);
        } catch (SQLException error) {
            close();
            throw H2Catalog.sqlError(error);
        }
    }

    private Map<String, Object> readRow() throws SQLException {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            row.put(columns.get(i), resultSet.getObject(i + 1));
        }
        return row;
    }

    static int serializedSize(Object value) {
        if (value == null) return 4;
        if (value instanceof byte[] raw) return raw.length;
        return value.toString().getBytes(StandardCharsets.UTF_8).length;
    }

    private int checkedRowSize(Map<String, Object> row) {
        int bytes = 0;
        for (Object value : row.values()) {
            try {
                bytes = Math.addExact(bytes, serializedSize(value));
            } catch (ArithmeticException error) {
                close();
                throw dataError("H2_RECORD_TOO_LARGE");
            }
        }
        return bytes;
    }

    @Override
    public void cancel() {
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        closeQuietly(resultSet);
        closeQuietly(statement);
        closeQuietly(connection);
        pendingRow = null;
    }

    private static void closeQuietly(AutoCloseable resource) {
        if (resource == null) return;
        try {
            resource.close();
        } catch (Exception ignored) {
        }
    }

    private ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, "H2 bounded read failed");
    }
}
