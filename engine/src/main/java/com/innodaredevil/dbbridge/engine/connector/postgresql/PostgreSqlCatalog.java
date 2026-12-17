package com.innodaredevil.dbbridge.engine.connector.postgresql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

final class PostgreSqlCatalog {
    private PostgreSqlCatalog() {
    }

    static PostgreSqlDiscovery discover(
        ConnectorConfig config,
        Function<String, String> secretResolver
    ) {
        PostgreSqlConfig.ConnectionSettings settings =
            PostgreSqlConfig.settings(config, secretResolver);
        try (Connection connection =
                 DriverManager.getConnection(settings.url(), settings.properties())) {
            return readDiscovery(connection);
        } catch (SQLException error) {
            throw sqlError(error);
        }
    }

    private static PostgreSqlDiscovery readDiscovery(Connection connection)
        throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        List<String> namespaces = new ArrayList<>();
        try (ResultSet rows = metadata.getSchemas()) {
            while (rows.next()) {
                String name = rows.getString("TABLE_SCHEM");
                if (!name.startsWith("pg_") && !"information_schema".equals(name)) {
                    namespaces.add(name);
                }
            }
        }
        List<PostgreSqlDiscovery.PostgreSqlTable> tables = new ArrayList<>();
        try (ResultSet rows = metadata.getTables(
                connection.getCatalog(), null, null,
                new String[]{"TABLE", "VIEW", "MATERIALIZED VIEW", "FOREIGN TABLE"})) {
            while (rows.next()) {
                String schema = rows.getString("TABLE_SCHEM");
                if (namespaces.contains(schema)) {
                    tables.add(readTable(connection, metadata, schema, rows));
                }
            }
        }
        return new PostgreSqlDiscovery(List.copyOf(namespaces), tables);
    }

    private static PostgreSqlDiscovery.PostgreSqlTable readTable(
        Connection connection,
        DatabaseMetaData metadata,
        String schema,
        ResultSet row
    ) throws SQLException {
        String table = row.getString("TABLE_NAME");
        String type = row.getString("TABLE_TYPE");
        List<PostgreSqlDiscovery.PostgreSqlColumn> columns = readColumns(
            connection, metadata, connection.getCatalog(), schema, table);
        List<PostgreSqlDiscovery.PostgreSqlKey> keys =
            readKeys(metadata, connection.getCatalog(), schema, table);
        List<PostgreSqlDiscovery.PostgreSqlIndex> indexes =
            readIndexes(metadata, connection.getCatalog(), schema, table, keys);
        List<PostgreSqlDiscovery.PostgreSqlConstraint> constraints =
            readConstraints(connection, schema, table);
        return new PostgreSqlDiscovery.PostgreSqlTable(
            schema, table, type, columns, keys, indexes, constraints);
    }

    private static List<PostgreSqlDiscovery.PostgreSqlColumn> readColumns(
        Connection connection,
        DatabaseMetaData metadata,
        String catalog,
        String schema,
        String table
    ) throws SQLException {
        List<PostgreSqlDiscovery.PostgreSqlColumn> columns = new ArrayList<>();
        Set<String> identityColumns = readIdentityColumns(connection, schema, table);
        try (ResultSet rows = metadata.getColumns(catalog, schema, table, null)) {
            while (rows.next()) {
                String columnName = rows.getString("COLUMN_NAME");
                columns.add(new PostgreSqlDiscovery.PostgreSqlColumn(
                    columnName,
                    jdbcTypeName(rows.getInt("DATA_TYPE")),
                    rows.getString("TYPE_NAME"),
                    rows.getInt("ORDINAL_POSITION"),
                    rows.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls,
                    identityColumns.contains(columnName),
                    rows.getObject("COLUMN_DEF")));
            }
        }
        return List.copyOf(columns);
    }

    private static Set<String> readIdentityColumns(
        Connection connection,
        String schema,
        String table
    ) throws SQLException {
        Set<String> names = new java.util.LinkedHashSet<>();
        String sql = """
            SELECT attname
            FROM pg_attribute
            JOIN pg_class ON pg_class.oid = pg_attribute.attrelid
            JOIN pg_namespace ON pg_namespace.oid = pg_class.relnamespace
            WHERE pg_namespace.nspname = ?
              AND pg_class.relname = ?
              AND pg_attribute.attidentity <> ''
            """;
        try (java.sql.PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            statement.setString(2, table);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    names.add(rows.getString("attname"));
                }
            }
        }
        return Set.copyOf(names);
    }

    private static List<PostgreSqlDiscovery.PostgreSqlKey> readKeys(
        DatabaseMetaData metadata, String catalog, String schema, String table
    ) throws SQLException {
        List<PostgreSqlDiscovery.PostgreSqlKey> keys = new ArrayList<>();
        try (ResultSet rows = metadata.getPrimaryKeys(catalog, schema, table)) {
            while (rows.next()) {
                keys.add(new PostgreSqlDiscovery.PostgreSqlKey(
                    rows.getString("PK_NAME"),
                    rows.getString("COLUMN_NAME"),
                    rows.getInt("KEY_SEQ")));
            }
        }
        return List.copyOf(keys);
    }

    private static List<PostgreSqlDiscovery.PostgreSqlIndex> readIndexes(
        DatabaseMetaData metadata,
        String catalog,
        String schema,
        String table,
        List<PostgreSqlDiscovery.PostgreSqlKey> keys
    ) throws SQLException {
        List<PostgreSqlDiscovery.PostgreSqlIndex> indexes = new ArrayList<>();
        Set<String> primaryNames = keys.stream()
            .map(PostgreSqlDiscovery.PostgreSqlKey::name)
            .filter(name -> name != null)
            .collect(java.util.stream.Collectors.toSet());
        try (ResultSet rows = metadata.getIndexInfo(catalog, schema, table, false, false)) {
            while (rows.next()) {
                String name = rows.getString("INDEX_NAME");
                if (name != null) {
                    indexes.add(new PostgreSqlDiscovery.PostgreSqlIndex(
                        name,
                        rows.getString("COLUMN_NAME"),
                        !rows.getBoolean("NON_UNIQUE"),
                        primaryNames.contains(name)));
                }
            }
        }
        return List.copyOf(indexes);
    }

    private static List<PostgreSqlDiscovery.PostgreSqlConstraint> readConstraints(
        Connection connection,
        String schema,
        String table
    ) throws SQLException {
        List<PostgreSqlDiscovery.PostgreSqlConstraint> constraints = new ArrayList<>();
        String sql = """
            SELECT conname, contype, pg_get_constraintdef(oid)
            FROM pg_constraint
            WHERE connamespace = (SELECT oid FROM pg_namespace WHERE nspname = ?)
              AND conrelid = ?::regclass
            """;
        try (java.sql.PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            statement.setString(2, "\"" + schema.replace("\"", "\"\"")
                + "\".\"" + table.replace("\"", "\"\"") + "\"");
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    Map<String, Object> metadata = new LinkedHashMap<>();
                    metadata.put("definition", rows.getString(3));
                    constraints.add(new PostgreSqlDiscovery.PostgreSqlConstraint(
                        rows.getString(1), rows.getString(2), metadata));
                }
            }
        }
        return List.copyOf(constraints);
    }

    static String jdbcTypeName(int jdbcType) {
        try {
            return java.sql.JDBCType.valueOf(jdbcType).getName();
        } catch (IllegalArgumentException unknownType) {
            return "UNKNOWN";
        }
    }

    static ConnectorException sqlError(SQLException error) {
        String code = error.getSQLState();
        ConnectorException.ErrorCategory category;
        if (code != null && code.startsWith("28")) {
            category = ConnectorException.ErrorCategory.AUTHENTICATION;
        } else if ("42501".equals(code)) {
            category = ConnectorException.ErrorCategory.AUTHORIZATION;
        } else if (code != null
            && (code.startsWith("22") || code.startsWith("23"))) {
            category = ConnectorException.ErrorCategory.DATA;
        } else if (code != null && code.startsWith("42")) {
            category = ConnectorException.ErrorCategory.CONFIGURATION;
        } else {
            category = ConnectorException.ErrorCategory.CONNECTION;
        }
        boolean retryable = "08000".equals(code) || "08006".equals(code)
            || "40001".equals(code) || "40P01".equals(code);
        return new ConnectorException(
            category, code, retryable, "PostgreSQL catalog operation failed", error);
    }
}
