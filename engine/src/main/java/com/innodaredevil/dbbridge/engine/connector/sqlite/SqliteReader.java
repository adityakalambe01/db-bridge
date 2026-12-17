package com.innodaredevil.dbbridge.engine.connector.sqlite;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SqliteReader
    implements ConnectorLifecycle.BoundedReader<Map<String, Object>> {
    private final SqliteConfig.ConnectionSettings settings;
    private final String table;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet resultSet;
    private List<String> columns;
    private Map<String, Object> pendingRow;
    private boolean closed;

    SqliteReader(ConnectorConfig config, String namespace, String table) {
        if (namespace != null && !"main".equals(namespace)) {
            throw SqliteConfig.configuration("SQLite namespace must be 'main'");
        }
        if (table == null || table.isBlank()) {
            throw SqliteConfig.configuration("SQLite table is required");
        }
        settings = SqliteConfig.settings(config);
        this.table = table;
    }

    @Override
    public List<Map<String, Object>> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw dataError("SQLITE_READER_CLOSED");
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
                    throw SqliteCatalog.sqlError(error);
                }
            } else {
                pendingRow = null;
            }
            int rowBytes = checkedRowSize(row);
            if (rowBytes > limit.maxBytes()) {
                close();
                throw dataError("SQLITE_RECORD_TOO_LARGE");
            }
            int batchBytes;
            try {
                batchBytes = Math.addExact(bytes, rowBytes);
            } catch (ArithmeticException error) {
                close();
                throw dataError("SQLITE_BATCH_TOO_LARGE");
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
            connection = SqliteConfig.open(settings);
            statement = connection.prepareStatement(
                "SELECT * FROM " + SqliteIdentifiers.qualified(table));
            resultSet = statement.executeQuery();
            ResultSetMetaData metadata = resultSet.getMetaData();
            List<String> names = new ArrayList<>();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                names.add(metadata.getColumnLabel(index));
            }
            columns = List.copyOf(names);
        } catch (SQLException error) {
            close();
            throw SqliteCatalog.sqlError(error);
        }
    }

    private Map<String, Object> readRow() throws SQLException {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        for (int index = 0; index < columns.size(); index++) {
            row.put(columns.get(index), resultSet.getObject(index + 1));
        }
        return row;
    }

    static int serializedSize(Object value) {
        if (value == null) return 4;
        if (value instanceof byte[] bytes) return bytes.length;
        if (value instanceof CharSequence text) {
            return text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        }
        return value.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
    }

    private int checkedRowSize(Map<String, Object> row) {
        int bytes = 0;
        for (Object value : row.values()) {
            try {
                bytes = Math.addExact(bytes, serializedSize(value));
            } catch (ArithmeticException error) {
                close();
                throw dataError("SQLITE_RECORD_TOO_LARGE");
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
        closeResultSet();
        closeStatement();
        closeConnection();
        pendingRow = null;
    }

    private void closeResultSet() {
        try {
            if (resultSet != null) resultSet.close();
        } catch (SQLException ignored) {
        }
    }

    private void closeStatement() {
        try {
            if (statement != null) statement.close();
        } catch (SQLException ignored) {
        }
    }

    private void closeConnection() {
        try {
            if (connection != null) connection.close();
        } catch (SQLException ignored) {
        }
    }

    public boolean isClosed() {
        return closed;
    }

    private ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false,
            "SQLite bounded read failed");
    }
}
