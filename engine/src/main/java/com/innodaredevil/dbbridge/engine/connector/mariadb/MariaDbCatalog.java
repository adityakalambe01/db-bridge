package com.innodaredevil.dbbridge.engine.connector.mariadb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

final class MariaDbCatalog {
    private MariaDbCatalog() {}

    static MariaDbDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        MariaDbConfig.ConnectionSettings settings =
            MariaDbConfig.settings(config, secretResolver);
        try (Connection connection =
                 DriverManager.getConnection(settings.url(), settings.properties())) {
            ServerInfo info = readServerInfo(connection);
            DatabaseMetaData metadata = connection.getMetaData();
            List<MariaDbDiscovery.MariaDbTable> tables = new ArrayList<>();
            try (ResultSet rows = metadata.getTables(
                settings.database(), null, null, new String[]{"TABLE", "VIEW"})) {
                while (rows.next()) {
                    if (!settings.database().equals(rows.getString("TABLE_CAT"))) continue;
                    tables.add(readTable(connection, metadata, settings.database(),
                        rows.getString("TABLE_NAME"), rows.getString("TABLE_TYPE")));
                }
            }
            return new MariaDbDiscovery(
                List.of(settings.database()), tables, info.version(), info.sqlMode());
        } catch (SQLException error) {
            throw MariaDbErrors.sqlError(error);
        }
    }

    private static ServerInfo readServerInfo(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                 "SELECT VERSION(), @@sql_mode");
             ResultSet rows = statement.executeQuery()) {
            if (rows.next()) {
                return new ServerInfo(rows.getString(1), rows.getString(2));
            }
            return new ServerInfo("", "");
        }
    }

    private static MariaDbDiscovery.MariaDbTable readTable(
        Connection connection, DatabaseMetaData metadata,
        String database, String table, String type
    ) throws SQLException {
        Map<String, ColumnDetails> details = readColumnDetails(connection, database, table);
        List<MariaDbDiscovery.MariaDbColumn> columns = new ArrayList<>();
        try (ResultSet rows = metadata.getColumns(database, null, table, null)) {
            while (rows.next()) {
                if (!matchesTable(rows, database, table)) continue;
                String name = rows.getString("COLUMN_NAME");
                ColumnDetails detail = details.getOrDefault(name, ColumnDetails.EMPTY);
                Map<String, Object> vendor = new LinkedHashMap<>();
                vendor.put("unsigned",
                    detail.type().toLowerCase(Locale.ROOT).contains("unsigned"));
                vendor.put("extra", detail.extra());
                vendor.put("generationExpression", detail.generationExpression());
                vendor.put("collation", detail.collation());
                vendor.put("characterSet", detail.characterSet());
                columns.add(new MariaDbDiscovery.MariaDbColumn(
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
        List<MariaDbDiscovery.MariaDbKey> keys = new ArrayList<>();
        try (ResultSet rows = metadata.getPrimaryKeys(database, null, table)) {
            while (rows.next()) {
                if (!matchesTable(rows, database, table)) continue;
                keys.add(new MariaDbDiscovery.MariaDbKey(
                    rows.getString("PK_NAME"), rows.getString("COLUMN_NAME"),
                    rows.getInt("KEY_SEQ")));
            }
        }
        List<MariaDbDiscovery.MariaDbIndex> indexes = readIndexes(metadata, database, table);
        List<MariaDbDiscovery.MariaDbConstraint> constraints =
            readForeignKeys(metadata, database, table);
        return new MariaDbDiscovery.MariaDbTable(
            database, table, type, columns, keys, indexes, constraints);
    }

    private static Map<String, ColumnDetails> readColumnDetails(
        Connection connection, String database, String table
    ) throws SQLException {
        Map<String, ColumnDetails> details = new LinkedHashMap<>();
        String sql = """
            SELECT COLUMN_NAME, COLUMN_TYPE, EXTRA, GENERATION_EXPRESSION,
                   COLLATION_NAME, CHARACTER_SET_NAME
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ?
            ORDER BY ORDINAL_POSITION
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, database);
            statement.setString(2, table);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    details.put(rows.getString("COLUMN_NAME"), new ColumnDetails(
                        rows.getString("COLUMN_TYPE"),
                        rows.getString("EXTRA"),
                        rows.getString("GENERATION_EXPRESSION"),
                        rows.getString("COLLATION_NAME"),
                        rows.getString("CHARACTER_SET_NAME")));
                }
            }
        }
        return details;
    }

    private static List<MariaDbDiscovery.MariaDbIndex> readIndexes(
        DatabaseMetaData metadata, String database, String table
    ) throws SQLException {
        List<MariaDbDiscovery.MariaDbIndex> indexes = new ArrayList<>();
        try (ResultSet rows = metadata.getIndexInfo(database, null, table, false, false)) {
            while (rows.next()) {
                if (!matchesTable(rows, database, table)) continue;
                String name = rows.getString("INDEX_NAME");
                if (name != null) {
                    indexes.add(new MariaDbDiscovery.MariaDbIndex(
                        name, rows.getString("COLUMN_NAME"),
                        !rows.getBoolean("NON_UNIQUE"), "PRIMARY".equals(name)));
                }
            }
        }
        return List.copyOf(indexes);
    }

    private static List<MariaDbDiscovery.MariaDbConstraint> readForeignKeys(
        DatabaseMetaData metadata, String database, String table
    ) throws SQLException {
        List<MariaDbDiscovery.MariaDbConstraint> constraints = new ArrayList<>();
        try (ResultSet rows = metadata.getImportedKeys(database, null, table)) {
            while (rows.next()) {
                if (!database.equals(rows.getString("FKTABLE_CAT"))
                    || !table.equals(rows.getString("FKTABLE_NAME"))) continue;
                Map<String, Object> vendor = new LinkedHashMap<>();
                vendor.put("foreignTable", rows.getString("PKTABLE_NAME"));
                vendor.put("foreignColumn", rows.getString("PKCOLUMN_NAME"));
                vendor.put("localColumn", rows.getString("FKCOLUMN_NAME"));
                vendor.put("updateRule", rows.getShort("UPDATE_RULE"));
                vendor.put("deleteRule", rows.getShort("DELETE_RULE"));
                constraints.add(new MariaDbDiscovery.MariaDbConstraint(
                    rows.getString("FK_NAME"), "FOREIGN KEY", vendor));
            }
        }
        return List.copyOf(constraints);
    }

    private static boolean matchesTable(
        ResultSet rows, String database, String table
    ) throws SQLException {
        return database.equals(rows.getString("TABLE_CAT"))
            && table.equals(rows.getString("TABLE_NAME"));
    }

    private static String jdbcTypeName(int jdbcType) {
        try {
            return java.sql.JDBCType.valueOf(jdbcType).getName();
        } catch (IllegalArgumentException unknown) {
            return "UNKNOWN";
        }
    }

    private record ServerInfo(String version, String sqlMode) {}

    private record ColumnDetails(
        String type, String extra, String generationExpression,
        String collation, String characterSet
    ) {
        private static final ColumnDetails EMPTY =
            new ColumnDetails("", "", "", "", "");

        private ColumnDetails {
            type = type == null ? "" : type;
            extra = extra == null ? "" : extra;
            generationExpression = generationExpression == null ? "" : generationExpression;
            collation = collation == null ? "" : collation;
            characterSet = characterSet == null ? "" : characterSet;
        }
    }
}
