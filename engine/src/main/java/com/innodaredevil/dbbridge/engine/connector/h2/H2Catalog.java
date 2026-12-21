package com.innodaredevil.dbbridge.engine.connector.h2;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class H2Catalog {
    private H2Catalog() {}

    static H2Discovery discover(ConnectorConfig config) {
        H2Config.ConnectionSettings settings = H2Config.settings(config);
        try (Connection connection = H2Config.open(settings)) {
            DatabaseMetaData meta = connection.getMetaData();
            Set<String> schemas = new LinkedHashSet<>();
            try (ResultSet rs = meta.getSchemas()) {
                while (rs.next()) {
                    String schema = rs.getString("TABLE_SCHEM");
                    if (schema != null && !"INFORMATION_SCHEMA".equalsIgnoreCase(schema)) {
                        schemas.add(schema);
                    }
                }
            }
            List<H2Discovery.H2Table> tables = new ArrayList<>();
            for (String schema : schemas) {
                try (ResultSet rs = meta.getTables(null, schema, "%", new String[]{"TABLE", "VIEW"})) {
                    while (rs.next()) {
                        String name = rs.getString("TABLE_NAME");
                        String type = rs.getString("TABLE_TYPE");
                        tables.add(new H2Discovery.H2Table(
                            schema, name, type,
                            columns(meta, schema, name),
                            primaryKeys(meta, schema, name)));
                    }
                }
            }
            return new H2Discovery(List.copyOf(schemas), tables);
        } catch (SQLException error) {
            throw sqlError(error);
        }
    }

    private static List<H2Discovery.H2Column> columns(
        DatabaseMetaData meta, String schema, String table
    ) throws SQLException {
        List<H2Discovery.H2Column> cols = new ArrayList<>();
        try (ResultSet rs = meta.getColumns(null, schema, table, "%")) {
            while (rs.next()) {
                cols.add(new H2Discovery.H2Column(
                    rs.getString("COLUMN_NAME"),
                    rs.getString("TYPE_NAME"),
                    rs.getInt("ORDINAL_POSITION"),
                    rs.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls,
                    "YES".equalsIgnoreCase(rs.getString("IS_AUTOINCREMENT"))));
            }
        }
        cols.sort(Comparator.comparingInt(H2Discovery.H2Column::position));
        return cols;
    }

    private static List<String> primaryKeys(
        DatabaseMetaData meta, String schema, String table
    ) throws SQLException {
        record PkPart(String column, int seq) {}
        List<PkPart> parts = new ArrayList<>();
        try (ResultSet rs = meta.getPrimaryKeys(null, schema, table)) {
            while (rs.next()) {
                parts.add(new PkPart(rs.getString("COLUMN_NAME"), rs.getInt("KEY_SEQ")));
            }
        }
        parts.sort(Comparator.comparingInt(PkPart::seq));
        return parts.stream().map(PkPart::column).toList();
    }

    static ConnectorException sqlError(SQLException error) {
        String state = error.getSQLState();
        int code = error.getErrorCode();
        if (code == 90020 || "HYT00".equals(state)) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION, "H2_LOCKED", true,
                "H2 database file is locked or timed out");
        }
        if ("28000".equals(state)) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHENTICATION, "H2_AUTH", false,
                "H2 authentication failed");
        }
        if (state != null && state.startsWith("23")) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA, "H2_CONSTRAINT", false,
                "H2 constraint violation: " + error.getMessage());
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, "H2_SQL_ERROR", false,
            "H2 operation failed (SQLState " + (state == null ? "unknown" : state) + ")");
    }
}
