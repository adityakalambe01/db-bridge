package com.innodaredevil.dbbridge.engine.connector.mariadb;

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

public final class MariaDbReader
    implements ConnectorLifecycle.BoundedReader<Map<String, Object>> {
    private final MariaDbConfig.ConnectionSettings settings;
    private final String table;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet resultSet;
    private List<String> columns;
    private Set<Integer> binaryColumns = Set.of();
    private Map<String, Object> pendingRow;
    private List<MariaDbStreamingValue> activeStreams = List.of();
    private boolean closed;

    MariaDbReader(
        ConnectorConfig config, Function<String, String> secretResolver,
        String namespace, String table
    ) {
        settings = MariaDbConfig.settings(config, secretResolver);
        if (namespace != null && !settings.database().equals(namespace)) {
            throw MariaDbConfig.configuration("MariaDB namespace does not match configured database");
        }
        if (table == null || table.isBlank()) {
            throw MariaDbConfig.configuration("MariaDB table is required");
        }
        this.table = table;
    }

    @Override
    public List<Map<String, Object>> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw dataError("MARIADB_READER_CLOSED");
        if (activeStreams.stream().anyMatch(stream -> !stream.isFullyConsumed())) {
            throw dataError("MARIADB_STREAM_NOT_CONSUMED");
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
                    throw MariaDbErrors.sqlError(error);
                }
            } else {
                pendingRow = null;
            }
            int rowBytes = checkedRowSize(row);
            if (rowBytes > limit.maxBytes()) {
                close();
                throw dataError("MARIADB_RECORD_TOO_LARGE");
            }
            int batchBytes;
            try {
                batchBytes = Math.addExact(bytes, rowBytes);
            } catch (ArithmeticException error) {
                close();
                throw dataError("MARIADB_BATCH_TOO_LARGE");
            }
            if (batchBytes > limit.maxBytes()) {
                pendingRow = row;
                break;
            }
            List<MariaDbStreamingValue> streams = streamingValues(row);
            if (!streams.isEmpty()) {
                MariaDbStreamingValue.ByteBudget budget =
                    new MariaDbStreamingValue.ByteBudget(limit.maxBytes() - batchBytes);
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
                "SELECT * FROM " + MariaDbIdentifiers.qualified(settings.database(), table),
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
            throw MariaDbErrors.sqlError(error);
        }
    }

    private Map<String, Object> readRow() throws SQLException {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        for (int index = 0; index < columns.size(); index++) {
            int column = index + 1;
            if (binaryColumns.contains(column)) {
                InputStream stream = resultSet.getBinaryStream(column);
                row.put(columns.get(index),
                    stream == null ? null : new MariaDbStreamingValue(stream));
            } else {
                row.put(columns.get(index), resultSet.getObject(column));
            }
        }
        return row;
    }

    static int serializedSize(Object value) {
        if (value == null) return 4;
        if (value instanceof MariaDbStreamingValue) return 0;
        if (value instanceof InputStream) throw dataError("MARIADB_STREAM_MUST_BE_BOUNDED");
        if (value instanceof byte[] bytes) return bytes.length;
        if (value instanceof java.sql.Blob blob) {
            try {
                return Math.toIntExact(blob.length());
            } catch (SQLException | ArithmeticException error) {
                throw dataError("MARIADB_VALUE_SIZE_UNAVAILABLE");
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
            throw dataError("MARIADB_RECORD_TOO_LARGE");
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
            .forEach(MariaDbReader::closeQuietly);
        activeStreams.forEach(MariaDbReader::closeQuietly);
        pendingRow = null;
        activeStreams = List.of();
    }

    private static List<MariaDbStreamingValue> streamingValues(Map<String, Object> row) {
        return row.values().stream()
            .filter(MariaDbStreamingValue.class::isInstance)
            .map(MariaDbStreamingValue.class::cast)
            .toList();
    }

    private static void closeQuietly(MariaDbStreamingValue stream) {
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
            "MariaDB bounded read failed");
    }
}
