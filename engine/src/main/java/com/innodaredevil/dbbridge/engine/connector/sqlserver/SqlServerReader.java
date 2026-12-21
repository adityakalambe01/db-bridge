package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class SqlServerReader
    implements ConnectorLifecycle.BoundedReader<Map<String, Object>> {
    private final SqlServerConfig.ConnectionSettings settings;
    private final String schema;
    private final String table;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet resultSet;
    private List<String> columns;
    private Set<Integer> binaryColumns = Set.of();
    private Map<String, Object> pendingRow;
    private List<SqlServerStreamingValue> activeStreams = List.of();
    private boolean closed;

    SqlServerReader(
        ConnectorConfig config, Function<String, String> secretResolver,
        String namespace, String table
    ) {
        settings = SqlServerConfig.settings(config, secretResolver);
        this.schema = (namespace == null || namespace.isBlank())
            ? settings.schema() : namespace.trim();
        if (table == null || table.isBlank()) {
            throw SqlServerConfig.configuration("SQL Server table is required");
        }
        this.table = table;
    }

    @Override
    public List<Map<String, Object>> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw dataError("SQLSERVER_READER_CLOSED");
        if (activeStreams.stream().anyMatch(stream -> !stream.isFullyConsumed())) {
            throw dataError("SQLSERVER_STREAM_NOT_CONSUMED");
        }
        activeStreams = List.of();
        ensureStarted(limit.maxRecords());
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
                    throw SqlServerErrors.sqlError(error);
                }
            } else {
                pendingRow = null;
            }
            int rowBytes = checkedRowSize(row);
            if (rowBytes > limit.maxBytes()) {
                close();
                throw dataError("SQLSERVER_RECORD_TOO_LARGE");
            }
            int batchBytes;
            try {
                batchBytes = Math.addExact(bytes, rowBytes);
            } catch (ArithmeticException error) {
                close();
                throw dataError("SQLSERVER_BATCH_TOO_LARGE");
            }
            if (batchBytes > limit.maxBytes()) {
                pendingRow = row;
                break;
            }
            List<SqlServerStreamingValue> streams = streamingValues(row);
            if (!streams.isEmpty()) {
                SqlServerStreamingValue.ByteBudget budget =
                    new SqlServerStreamingValue.ByteBudget(limit.maxBytes() - batchBytes);
                streams.forEach(stream -> stream.addBudget(budget));
                activeStreams = streams;
            }
            bytes = batchBytes;
            batch.add(row);
            if (!streams.isEmpty()) break;
        }
        return List.copyOf(batch);
    }

    private void ensureStarted(int fetchSize) {
        if (resultSet != null) return;
        try {
            connection = DriverManager.getConnection(settings.url(), settings.properties());
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            statement = connection.prepareStatement(
                "SELECT * FROM " + SqlServerIdentifiers.qualified(schema, table),
                ResultSet.TYPE_FORWARD_ONLY,
                ResultSet.CONCUR_READ_ONLY);
            statement.setFetchSize(fetchSize);
            resultSet = statement.executeQuery();
            ResultSetMetaData metadata = resultSet.getMetaData();
            List<String> names = new ArrayList<>();
            Set<Integer> binary = new HashSet<>();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                names.add(metadata.getColumnLabel(index));
                int type = metadata.getColumnType(index);
                if (type == java.sql.Types.BLOB || type == java.sql.Types.BINARY
                    || type == java.sql.Types.VARBINARY || type == java.sql.Types.LONGVARBINARY) {
                    binary.add(index);
                }
            }
            columns = List.copyOf(names);
            binaryColumns = Set.copyOf(binary);
        } catch (SQLException error) {
            close();
            throw SqlServerErrors.sqlError(error);
        }
    }

    private Map<String, Object> readRow() throws SQLException {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        for (int index = 0; index < columns.size(); index++) {
            int column = index + 1;
            if (binaryColumns.contains(column)) {
                InputStream stream = resultSet.getBinaryStream(column);
                row.put(columns.get(index),
                    stream == null ? null : new SqlServerStreamingValue(stream));
            } else {
                row.put(columns.get(index), resultSet.getObject(column));
            }
        }
        return row;
    }

    static int serializedSize(Object value) {
        if (value == null) return 4;
        if (value instanceof SqlServerStreamingValue) return 0;
        if (value instanceof InputStream) throw dataError("SQLSERVER_STREAM_MUST_BE_BOUNDED");
        if (value instanceof byte[] bytes) return bytes.length;
        if (value instanceof java.sql.Blob blob) {
            try {
                return Math.toIntExact(blob.length());
            } catch (SQLException | ArithmeticException error) {
                throw dataError("SQLSERVER_VALUE_SIZE_UNAVAILABLE");
            }
        }
        return value.toString().getBytes(StandardCharsets.UTF_8).length;
    }

    private int checkedRowSize(Map<String, Object> row) {
        int bytes = 0;
        try {
            for (Object value : row.values()) {
                bytes = Math.addExact(bytes, serializedSize(value));
            }
            return bytes;
        } catch (ConnectorException error) {
            close();
            throw error;
        } catch (ArithmeticException error) {
            close();
            throw dataError("SQLSERVER_RECORD_TOO_LARGE");
        }
    }

    @Override
    public void cancel() {
        try {
            if (statement != null) statement.cancel();
        } catch (SQLException ignored) {
        }
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        closeResultSet();
        closeStatement();
        closeConnection();
        streamingValues(pendingRow == null ? Map.of() : pendingRow)
            .forEach(SqlServerReader::closeQuietly);
        activeStreams.forEach(SqlServerReader::closeQuietly);
        pendingRow = null;
        activeStreams = List.of();
    }

    private static List<SqlServerStreamingValue> streamingValues(Map<String, Object> row) {
        return row.values().stream()
            .filter(SqlServerStreamingValue.class::isInstance)
            .map(SqlServerStreamingValue.class::cast)
            .toList();
    }

    private static void closeQuietly(SqlServerStreamingValue stream) {
        try {
            stream.close();
        } catch (java.io.IOException ignored) {
        }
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

    private static ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false,
            "SQL Server bounded read failed");
    }
}
