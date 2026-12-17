package com.innodaredevil.dbbridge.engine.connector.mysql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

final class MySqlCatalog {
    private MySqlCatalog() {}

    static MySqlDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        MySqlConfig.ConnectionSettings settings = MySqlConfig.settings(config, secretResolver);
        try (Connection connection =
                 DriverManager.getConnection(settings.url(), settings.properties())) {
            DatabaseMetaData metadata = connection.getMetaData();
            List<MySqlDiscovery.MySqlTable> tables = new ArrayList<>();
            try (ResultSet rows = metadata.getTables(
                settings.database(), null, null, new String[]{"TABLE", "VIEW"})) {
                while (rows.next()) {
                    tables.add(readTable(connection, metadata, settings.database(),
                        rows.getString("TABLE_NAME"), rows.getString("TABLE_TYPE")));
                }
            }
            return new MySqlDiscovery(List.of(settings.database()), tables);
        } catch (SQLException error) {
            throw sqlError(error);
        }
    }

    private static MySqlDiscovery.MySqlTable readTable(
        Connection connection, DatabaseMetaData metadata,
        String database, String table, String type
    ) throws SQLException {
        Map<String, ColumnDetails> details = readColumnDetails(connection, database, table);
        List<MySqlDiscovery.MySqlColumn> columns = new ArrayList<>();
        try (ResultSet rows = metadata.getColumns(database, null, table, null)) {
            while (rows.next()) {
                String name = rows.getString("COLUMN_NAME");
                ColumnDetails detail = details.getOrDefault(name, ColumnDetails.EMPTY);
                Map<String, Object> vendor = new LinkedHashMap<>();
                vendor.put("unsigned", detail.type().toLowerCase(Locale.ROOT).contains("unsigned"));
                vendor.put("extra", detail.extra());
                vendor.put("generationExpression", detail.generationExpression());
                vendor.put("collation", detail.collation());
                columns.add(new MySqlDiscovery.MySqlColumn(
                    name,
                    jdbcTypeName(rows.getInt("DATA_TYPE")),
                    rows.getString("TYPE_NAME"),
                    rows.getInt("ORDINAL_POSITION"),
                    rows.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls,
                    detail.extra().toLowerCase(Locale.ROOT).contains("auto_increment"),
                    rows.getObject("COLUMN_DEF"),
                    vendor));
            }
        }
        List<MySqlDiscovery.MySqlKey> keys = new ArrayList<>();
        try (ResultSet rows = metadata.getPrimaryKeys(database, null, table)) {
            while (rows.next()) {
                keys.add(new MySqlDiscovery.MySqlKey(
                    rows.getString("PK_NAME"), rows.getString("COLUMN_NAME"),
                    rows.getInt("KEY_SEQ")));
            }
        }
        List<MySqlDiscovery.MySqlIndex> indexes = readIndexes(metadata, database, table);
        List<MySqlDiscovery.MySqlConstraint> constraints =
            readForeignKeys(metadata, database, table);
        return new MySqlDiscovery.MySqlTable(
            database, table, type, columns, keys, indexes, constraints);
    }

    private static Map<String, ColumnDetails> readColumnDetails(
        Connection connection, String database, String table
    ) throws SQLException {
        Map<String, ColumnDetails> details = new LinkedHashMap<>();
        String sql = """
            SELECT COLUMN_NAME, COLUMN_TYPE, EXTRA, GENERATION_EXPRESSION, COLLATION_NAME
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ?
            ORDER BY ORDINAL_POSITION
            """;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, database);
            statement.setString(2, table);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    details.put(rows.getString("COLUMN_NAME"), new ColumnDetails(
                        rows.getString("COLUMN_TYPE"),
                        rows.getString("EXTRA"),
                        rows.getString("GENERATION_EXPRESSION"),
                        rows.getString("COLLATION_NAME")));
                }
            }
        }
        return details;
    }

    private static List<MySqlDiscovery.MySqlIndex> readIndexes(
        DatabaseMetaData metadata, String database, String table
    ) throws SQLException {
        List<MySqlDiscovery.MySqlIndex> indexes = new ArrayList<>();
        try (ResultSet rows = metadata.getIndexInfo(database, null, table, false, false)) {
            while (rows.next()) {
                String name = rows.getString("INDEX_NAME");
                if (name != null) {
                    indexes.add(new MySqlDiscovery.MySqlIndex(
                        name, rows.getString("COLUMN_NAME"),
                        !rows.getBoolean("NON_UNIQUE"), "PRIMARY".equals(name)));
                }
            }
        }
        return List.copyOf(indexes);
    }

    private static List<MySqlDiscovery.MySqlConstraint> readForeignKeys(
        DatabaseMetaData metadata, String database, String table
    ) throws SQLException {
        List<MySqlDiscovery.MySqlConstraint> constraints = new ArrayList<>();
        try (ResultSet rows = metadata.getImportedKeys(database, null, table)) {
            while (rows.next()) {
                Map<String, Object> vendor = new LinkedHashMap<>();
                vendor.put("foreignTable", rows.getString("PKTABLE_NAME"));
                vendor.put("foreignColumn", rows.getString("PKCOLUMN_NAME"));
                vendor.put("localColumn", rows.getString("FKCOLUMN_NAME"));
                vendor.put("updateRule", rows.getShort("UPDATE_RULE"));
                vendor.put("deleteRule", rows.getShort("DELETE_RULE"));
                constraints.add(new MySqlDiscovery.MySqlConstraint(
                    rows.getString("FK_NAME"), "FOREIGN KEY", vendor));
            }
        }
        return List.copyOf(constraints);
    }

    private static String jdbcTypeName(int jdbcType) {
        try {
            return java.sql.JDBCType.valueOf(jdbcType).getName();
        } catch (IllegalArgumentException unknown) {
            return "UNKNOWN";
        }
    }

    static ConnectorException sqlError(SQLException error) {
        String state = error.getSQLState();
        int vendorCode = error.getErrorCode();
        ConnectorException.ErrorCategory category;
        if (hasStreamLimitCause(error)) {
            category = ConnectorException.ErrorCategory.DATA;
        } else if (state != null && state.startsWith("28")) {
            category = ConnectorException.ErrorCategory.AUTHENTICATION;
        } else if (state != null && state.startsWith("42")
            && (vendorCode == 1044 || vendorCode == 1142 || vendorCode == 1227)) {
            category = ConnectorException.ErrorCategory.AUTHORIZATION;
        } else if (state != null && (state.startsWith("22") || state.startsWith("23"))) {
            category = ConnectorException.ErrorCategory.DATA;
        } else if (state != null && state.startsWith("42")) {
            category = ConnectorException.ErrorCategory.CONFIGURATION;
        } else {
            category = ConnectorException.ErrorCategory.CONNECTION;
        }
        boolean retryable = state != null && state.startsWith("08")
            || "40001".equals(state) || vendorCode == 1205 || vendorCode == 1213;
        return new ConnectorException(
            category, Integer.toString(vendorCode), retryable,
            "MySQL operation failed", error);
    }

    private static boolean hasStreamLimitCause(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof IOException
                && "MySQL stream exceeded its byte limit".equals(cause.getMessage())) {
                return true;
            }
        }
        return false;
    }

    private record ColumnDetails(
        String type, String extra, String generationExpression, String collation
    ) {
        private static final ColumnDetails EMPTY =
            new ColumnDetails("", "", "", "");

        private ColumnDetails {
            type = type == null ? "" : type;
            extra = extra == null ? "" : extra;
            generationExpression = generationExpression == null ? "" : generationExpression;
            collation = collation == null ? "" : collation;
        }
    }
}
