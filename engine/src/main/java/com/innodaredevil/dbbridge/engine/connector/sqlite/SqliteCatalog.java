package com.innodaredevil.dbbridge.engine.connector.sqlite;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class SqliteCatalog {
    private SqliteCatalog() {}

    static SqliteDiscovery discover(ConnectorConfig config) {
        SqliteConfig.ConnectionSettings settings = SqliteConfig.settings(config);
        try (Connection connection = SqliteConfig.open(settings)) {
            DatabaseMetaData metadata = connection.getMetaData();
            List<SqliteDiscovery.SqliteTable> tables = new ArrayList<>();
            try (ResultSet rows = metadata.getTables(
                null, null, null, new String[]{"TABLE", "VIEW"})) {
                while (rows.next()) {
                    String name = rows.getString("TABLE_NAME");
                    if (!name.startsWith("sqlite_")) {
                        tables.add(readTable(connection, metadata, name,
                            rows.getString("TABLE_TYPE")));
                    }
                }
            }
            return new SqliteDiscovery(List.of("main"), tables);
        } catch (SQLException error) {
            throw sqlError(error);
        }
    }

    private static SqliteDiscovery.SqliteTable readTable(
        Connection connection, DatabaseMetaData metadata, String table, String type
    ) throws SQLException {
        List<SqliteDiscovery.SqliteKey> keys = new ArrayList<>();
        try (ResultSet rows = metadata.getPrimaryKeys(null, null, table)) {
            while (rows.next()) {
                keys.add(new SqliteDiscovery.SqliteKey(
                    rows.getString("PK_NAME"), rows.getString("COLUMN_NAME"),
                    rows.getInt("KEY_SEQ")));
            }
        }
        boolean rowidTable = "TABLE".equalsIgnoreCase(type)
            && keys.size() == 1
            && "INTEGER".equalsIgnoreCase(columnType(metadata, table, keys.get(0).column()))
            && !hasPrimaryKeyIndex(connection, table)
            && !isWithoutRowid(connection, table);
        List<SqliteDiscovery.SqliteColumn> columns = new ArrayList<>();
        try (ResultSet rows = metadata.getColumns(null, null, table, null)) {
            while (rows.next()) {
                String name = rows.getString("COLUMN_NAME");
                columns.add(new SqliteDiscovery.SqliteColumn(
                    name,
                    jdbcTypeName(rows.getInt("DATA_TYPE")),
                    rows.getString("TYPE_NAME"),
                    rows.getInt("ORDINAL_POSITION"),
                    rows.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls,
                    rowidTable && keys.get(0).column().equals(name),
                    rows.getObject("COLUMN_DEF")));
            }
        }
        List<SqliteDiscovery.SqliteIndex> indexes = new ArrayList<>();
        try (ResultSet rows = metadata.getIndexInfo(null, null, table, false, false)) {
            while (rows.next()) {
                String name = rows.getString("INDEX_NAME");
                if (name != null) {
                    indexes.add(new SqliteDiscovery.SqliteIndex(
                        name, rows.getString("COLUMN_NAME"),
                        !rows.getBoolean("NON_UNIQUE"),
                        name.startsWith("sqlite_autoindex")));
                }
            }
        }
        List<SqliteDiscovery.SqliteConstraint> constraints = new ArrayList<>();
        try (ResultSet rows = metadata.getImportedKeys(null, null, table)) {
            while (rows.next()) {
                Map<String, Object> vendor = new LinkedHashMap<>();
                vendor.put("foreignTable", rows.getString("PKTABLE_NAME"));
                vendor.put("foreignColumn", rows.getString("PKCOLUMN_NAME"));
                vendor.put("localColumn", rows.getString("FKCOLUMN_NAME"));
                constraints.add(new SqliteDiscovery.SqliteConstraint(
                    rows.getString("FK_NAME"), "FOREIGN KEY", vendor));
            }
        }
        return new SqliteDiscovery.SqliteTable(
            "main", table, type, columns, keys, indexes, constraints);
    }

    private static String columnType(
        DatabaseMetaData metadata, String table, String column
    ) throws SQLException {
        try (ResultSet rows = metadata.getColumns(null, null, table, column)) {
            return rows.next() ? rows.getString("TYPE_NAME") : null;
        }
    }

    private static boolean isWithoutRowid(Connection connection, String table)
        throws SQLException {
        try (var statement = connection.prepareStatement(
                "SELECT sql FROM sqlite_master WHERE type = ? AND name = ?")) {
            statement.setString(1, "table");
            statement.setString(2, table);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() && rows.getString(1) != null
                    && rows.getString(1).toUpperCase(java.util.Locale.ROOT)
                        .contains("WITHOUT ROWID");
            }
        }
    }

    private static boolean hasPrimaryKeyIndex(Connection connection, String table)
        throws SQLException {
        try (var statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                 "PRAGMA index_list(" + SqliteIdentifiers.quote(table) + ")")) {
            while (rows.next()) {
                if ("pk".equalsIgnoreCase(rows.getString("origin"))) return true;
            }
            return false;
        }
    }

    static ConnectorException sqlError(SQLException error) {
        String state = error.getSQLState();
        String message = error.getMessage();
        if (message != null && message.toLowerCase(java.util.Locale.ROOT).contains("locked")) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "SQLITE_BUSY", true, "SQLite database is busy or locked", error);
        }
        if ("SQLITE_BUSY".equals(state) || "5".equals(state)) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "SQLITE_BUSY", true, "SQLite database is busy", error);
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.UNKNOWN,
            "SQLITE_ERROR", false, "SQLite operation failed", error);
    }

    private static String jdbcTypeName(int dataType) {
        return switch (dataType) {
            case java.sql.Types.INTEGER, java.sql.Types.BIGINT -> "INTEGER";
            case java.sql.Types.REAL, java.sql.Types.FLOAT, java.sql.Types.DOUBLE -> "REAL";
            case java.sql.Types.BLOB, java.sql.Types.BINARY, java.sql.Types.VARBINARY -> "BLOB";
            case java.sql.Types.NULL -> "NULL";
            default -> "TEXT";
        };
    }
}
