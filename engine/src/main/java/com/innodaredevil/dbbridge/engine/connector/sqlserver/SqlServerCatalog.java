package com.innodaredevil.dbbridge.engine.connector.sqlserver;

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
import java.util.Map;
import java.util.function.Function;

final class SqlServerCatalog {
    private SqlServerCatalog() {}

    static SqlServerDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        SqlServerConfig.ConnectionSettings settings =
            SqlServerConfig.settings(config, secretResolver);
        try (Connection connection =
                 DriverManager.getConnection(settings.url(), settings.properties())) {
            DatabaseMetaData metadata = connection.getMetaData();
            List<SqlServerDiscovery.SqlServerTable> tables = new ArrayList<>();
            List<SqlServerDiscovery.TypeWarning> warnings = new ArrayList<>();
            try (ResultSet rows = metadata.getTables(
                settings.database(), settings.schema(), null, new String[]{"TABLE", "VIEW"})) {
                while (rows.next()) {
                    String schema = rows.getString("TABLE_SCHEM");
                    String tableName = rows.getString("TABLE_NAME");
                    if (!settings.schema().equals(schema)) continue;
                    String tableType = rows.getString("TABLE_TYPE");
                    tables.add(readTable(
                        connection, metadata, settings.database(),
                        schema, tableName, tableType, warnings));
                }
            }
            return new SqlServerDiscovery(List.of(settings.schema()), tables, warnings);
        } catch (SQLException error) {
            throw SqlServerErrors.sqlError(error);
        }
    }

    private static SqlServerDiscovery.SqlServerTable readTable(
        Connection connection, DatabaseMetaData metadata,
        String database, String schema, String table, String type,
        List<SqlServerDiscovery.TypeWarning> warnings
    ) throws SQLException {
        int temporalType = readTemporalType(connection, schema, table);
        SqlServerTypeSupport.inspectTemporalTable(schema, table, temporalType)
            .ifPresent(warnings::add);
        Map<String, ColumnDetails> details = readColumnDetails(connection, schema, table);
        List<SqlServerDiscovery.SqlServerColumn> columns = new ArrayList<>();
        try (ResultSet rows = metadata.getColumns(database, schema, table, null)) {
            while (rows.next()) {
                if (!matchesTable(rows, schema, table)) continue;
                String name = rows.getString("COLUMN_NAME");
                String nativeType = rows.getString("TYPE_NAME");
                ColumnDetails detail = details.getOrDefault(name, ColumnDetails.EMPTY);
                SqlServerTypeSupport.inspectColumnType(
                    schema, table, name, nativeType, detail.assemblyType())
                    .ifPresent(warnings::add);
                Map<String, Object> vendor = new LinkedHashMap<>();
                vendor.put("collation", detail.collation());
                vendor.put("computedDefinition", detail.computedDefinition());
                vendor.put("persisted", detail.persisted());
                vendor.put("assemblyType", detail.assemblyType());
                columns.add(new SqlServerDiscovery.SqlServerColumn(
                    name,
                    jdbcTypeName(rows.getInt("DATA_TYPE")),
                    nativeType,
                    rows.getInt("ORDINAL_POSITION"),
                    rows.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls,
                    detail.identity(),
                    detail.computed(),
                    rows.getObject("COLUMN_DEF"),
                    vendor));
            }
        }
        List<SqlServerDiscovery.SqlServerKey> keys = readPrimaryKeys(metadata, database, schema, table);
        java.util.Set<String> pkNames = keys.stream()
            .map(SqlServerDiscovery.SqlServerKey::name)
            .filter(java.util.Objects::nonNull)
            .collect(java.util.stream.Collectors.toSet());
        List<SqlServerDiscovery.SqlServerIndex> indexes =
            readIndexes(metadata, database, schema, table, pkNames);
        List<SqlServerDiscovery.SqlServerConstraint> constraints =
            readForeignKeys(metadata, database, schema, table);
        Map<String, Object> tableVendor = new LinkedHashMap<>();
        tableVendor.put("temporalType", temporalType);
        return new SqlServerDiscovery.SqlServerTable(
            schema, table, type, columns, keys, indexes, constraints, tableVendor);
    }

    private static int readTemporalType(
        Connection connection, String schema, String table
    ) throws SQLException {
        String sql = """
            SELECT t.temporal_type
            FROM sys.tables t
            JOIN sys.schemas s ON s.schema_id = t.schema_id
            WHERE s.name = ? AND t.name = ?
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            statement.setString(2, table);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? rows.getInt("temporal_type") : 0;
            }
        }
    }

    private static Map<String, ColumnDetails> readColumnDetails(
        Connection connection, String schema, String table
    ) throws SQLException {
        Map<String, ColumnDetails> details = new LinkedHashMap<>();
        String sql = """
            SELECT c.name, c.is_identity, c.is_computed, c.collation_name,
                   cc.definition AS computed_definition, cc.is_persisted,
                   ty.is_assembly_type
            FROM sys.columns c
            JOIN sys.objects o ON o.object_id = c.object_id
            JOIN sys.schemas s ON s.schema_id = o.schema_id
            LEFT JOIN sys.computed_columns cc
              ON cc.object_id = c.object_id AND cc.column_id = c.column_id
            JOIN sys.types ty ON ty.user_type_id = c.user_type_id
            WHERE s.name = ? AND o.name = ?
            ORDER BY c.column_id
            """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            statement.setString(2, table);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    details.put(rows.getString("name"), new ColumnDetails(
                        rows.getBoolean("is_identity"),
                        rows.getBoolean("is_computed"),
                        rows.getString("collation_name"),
                        rows.getString("computed_definition"),
                        rows.getBoolean("is_persisted"),
                        rows.getBoolean("is_assembly_type")));
                }
            }
        }
        return details;
    }

    private static List<SqlServerDiscovery.SqlServerKey> readPrimaryKeys(
        DatabaseMetaData metadata, String database, String schema, String table
    ) throws SQLException {
        List<SqlServerDiscovery.SqlServerKey> keys = new ArrayList<>();
        try (ResultSet rows = metadata.getPrimaryKeys(database, schema, table)) {
            while (rows.next()) {
                if (!matchesTable(rows, schema, table)) continue;
                keys.add(new SqlServerDiscovery.SqlServerKey(
                    rows.getString("PK_NAME"), rows.getString("COLUMN_NAME"),
                    rows.getInt("KEY_SEQ")));
            }
        }
        return List.copyOf(keys);
    }

    private static List<SqlServerDiscovery.SqlServerIndex> readIndexes(
        DatabaseMetaData metadata, String database, String schema, String table,
        java.util.Set<String> primaryKeyNames
    ) throws SQLException {
        List<SqlServerDiscovery.SqlServerIndex> indexes = new ArrayList<>();
        try (ResultSet rows = metadata.getIndexInfo(database, schema, table, false, false)) {
            while (rows.next()) {
                if (!matchesTable(rows, schema, table)) continue;
                String name = rows.getString("INDEX_NAME");
                if (name != null) {
                    indexes.add(new SqlServerDiscovery.SqlServerIndex(
                        name, rows.getString("COLUMN_NAME"),
                        !rows.getBoolean("NON_UNIQUE"), primaryKeyNames.contains(name)));
                }
            }
        }
        return List.copyOf(indexes);
    }

    private static List<SqlServerDiscovery.SqlServerConstraint> readForeignKeys(
        DatabaseMetaData metadata, String database, String schema, String table
    ) throws SQLException {
        List<SqlServerDiscovery.SqlServerConstraint> constraints = new ArrayList<>();
        try (ResultSet rows = metadata.getImportedKeys(database, schema, table)) {
            while (rows.next()) {
                if (!schema.equals(rows.getString("FKTABLE_SCHEM"))
                    || !table.equals(rows.getString("FKTABLE_NAME"))) continue;
                Map<String, Object> vendor = new LinkedHashMap<>();
                vendor.put("foreignSchema", rows.getString("PKTABLE_SCHEM"));
                vendor.put("foreignTable", rows.getString("PKTABLE_NAME"));
                vendor.put("foreignColumn", rows.getString("PKCOLUMN_NAME"));
                vendor.put("localColumn", rows.getString("FKCOLUMN_NAME"));
                vendor.put("updateRule", rows.getShort("UPDATE_RULE"));
                vendor.put("deleteRule", rows.getShort("DELETE_RULE"));
                constraints.add(new SqlServerDiscovery.SqlServerConstraint(
                    rows.getString("FK_NAME"), "FOREIGN KEY", vendor));
            }
        }
        return List.copyOf(constraints);
    }

    private static boolean matchesTable(
        ResultSet rows, String schema, String table
    ) throws SQLException {
        return schema.equals(rows.getString("TABLE_SCHEM"))
            && table.equals(rows.getString("TABLE_NAME"));
    }

    private static String jdbcTypeName(int jdbcType) {
        try {
            return java.sql.JDBCType.valueOf(jdbcType).getName();
        } catch (IllegalArgumentException unknown) {
            return "UNKNOWN";
        }
    }

    private record ColumnDetails(
        boolean identity, boolean computed, String collation,
        String computedDefinition, boolean persisted, boolean assemblyType
    ) {
        private static final ColumnDetails EMPTY =
            new ColumnDetails(false, false, "", "", false, false);

        private ColumnDetails {
            collation = collation == null ? "" : collation;
            computedDefinition = computedDefinition == null ? "" : computedDefinition;
        }
    }
}
