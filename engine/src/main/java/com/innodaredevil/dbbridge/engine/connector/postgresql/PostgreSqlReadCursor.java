package com.innodaredevil.dbbridge.engine.connector.postgresql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.io.InputStream;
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
import java.util.Set;

final class PostgreSqlReadCursor implements AutoCloseable {
    private final Object lifecycleLock = new Object();
    private final PostgreSqlConfig.ConnectionSettings settings;
    private final String namespace;
    private final String table;
    private final ConnectionOpener connectionOpener;
    private volatile Connection connection;
    private volatile PreparedStatement statement;
    private ResultSet resultSet;
    private List<String> columnNames;
    private Set<Integer> binaryColumns = Set.of();
    private volatile boolean cancelled;
    private volatile boolean closed;

    PostgreSqlReadCursor(
        PostgreSqlConfig.ConnectionSettings settings,
        String namespace,
        String table
    ) {
        this(settings, namespace, table,
            () -> DriverManager.getConnection(settings.url(), settings.properties()));
    }

    PostgreSqlReadCursor(
        PostgreSqlConfig.ConnectionSettings settings,
        String namespace,
        String table,
        ConnectionOpener connectionOpener
    ) {
        this.settings = settings;
        this.namespace = namespace;
        this.table = table;
        this.connectionOpener = connectionOpener;
    }

    boolean next() {
        ensureStarted();
        ResultSet activeResultSet = resultSet;
        if (closed || cancelled || activeResultSet == null) {
            throw dataError("POSTGRES_READ_CANCELLED");
        }
        try {
            return activeResultSet.next();
        } catch (SQLException error) {
            close();
            throw PostgreSqlCatalog.sqlError(error);
        }
    }

    LinkedHashMap<String, Object> readCurrentRow() {
        ResultSet activeResultSet = resultSet;
        if (closed || activeResultSet == null) {
            throw dataError("POSTGRES_READ_CANCELLED");
        }
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        try {
            for (int index = 0; index < columnNames.size(); index++) {
                int column = index + 1;
                Object value;
                if (binaryColumns.contains(column)) {
                    InputStream input = activeResultSet.getBinaryStream(column);
                    value = input == null ? null : new PostgreSqlStreamingValue(input);
                } else {
                    value = activeResultSet.getObject(column);
                }
                row.put(columnNames.get(index), value);
            }
            return row;
        } catch (SQLException error) {
            row.values().stream()
                .filter(PostgreSqlStreamingValue.class::isInstance)
                .map(PostgreSqlStreamingValue.class::cast)
                .forEach(PostgreSqlReadCursor::closeQuietly);
            close();
            throw PostgreSqlCatalog.sqlError(error);
        }
    }

    void cancel() {
        cancelled = true;
        PreparedStatement activeStatement = statement;
        if (activeStatement != null) {
            try {
                activeStatement.cancel();
            } catch (SQLException ignored) {
            }
        }
        close();
    }

    boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        Connection oldConnection;
        PreparedStatement oldStatement;
        ResultSet oldResultSet;
        synchronized (lifecycleLock) {
            closed = true;
            oldConnection = connection;
            oldStatement = statement;
            oldResultSet = resultSet;
            connection = null;
            statement = null;
            resultSet = null;
        }
        closeResources(oldResultSet, oldStatement, oldConnection);
    }

    private void ensureStarted() {
        if (resultSet != null || closed) {
            return;
        }
        Connection newConnection = null;
        PreparedStatement newStatement = null;
        ResultSet newResultSet = null;
        try {
            newConnection = connectionOpener.open();
            newConnection.setReadOnly(true);
            newConnection.setAutoCommit(false);
            newStatement = newConnection.prepareStatement(
                "SELECT * FROM " + PostgreSqlIdentifiers.qualified(namespace, table));
            newStatement.setFetchSize(100);
            synchronized (lifecycleLock) {
                if (cancelled || closed) {
                    closeResources(null, newStatement, newConnection);
                    return;
                }
                connection = newConnection;
                statement = newStatement;
            }
            newResultSet = newStatement.executeQuery();
            ResultSetMetaData metadata = newResultSet.getMetaData();
            List<String> names = new ArrayList<>(metadata.getColumnCount());
            Set<Integer> binary = new HashSet<>();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                names.add(metadata.getColumnLabel(index));
                if ("bytea".equalsIgnoreCase(metadata.getColumnTypeName(index))) {
                    binary.add(index);
                }
            }
            synchronized (lifecycleLock) {
                if (cancelled || closed) {
                    closeResources(newResultSet, newStatement, newConnection);
                    return;
                }
                resultSet = newResultSet;
                columnNames = List.copyOf(names);
                binaryColumns = Set.copyOf(binary);
            }
        } catch (SQLException error) {
            closeResources(newResultSet, newStatement, newConnection);
            close();
            throw PostgreSqlCatalog.sqlError(error);
        }
    }

    private static void closeResources(
        ResultSet resultSet,
        PreparedStatement statement,
        Connection connection
    ) {
        try {
            if (resultSet != null) {
                resultSet.close();
            }
        } catch (SQLException ignored) {
        }
        try {
            if (statement != null) {
                statement.close();
            }
        } catch (SQLException ignored) {
        }
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
        }
    }

    private static void closeQuietly(PostgreSqlStreamingValue stream) {
        try {
            stream.close();
        } catch (java.io.IOException ignored) {
        }
    }

    private static ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA,
            code,
            false,
            "PostgreSQL bounded read failed");
    }

    @FunctionalInterface
    interface ConnectionOpener {
        Connection open() throws SQLException;
    }
}
