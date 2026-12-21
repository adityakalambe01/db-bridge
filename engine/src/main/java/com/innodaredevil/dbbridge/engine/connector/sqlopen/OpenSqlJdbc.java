package com.innodaredevil.dbbridge.engine.connector.sqlopen;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reusable JDBC discovery and bounded read/write helpers parameterized by
 * provider-owned URL, identifier quoting, and error classification.
 */
public final class OpenSqlJdbc {
    private OpenSqlJdbc() {}

    public record TableMeta(
        String schema, String name, String type, List<ColumnMeta> columns, List<String> primaryKeys
    ) {}

    public record ColumnMeta(
        String name, String nativeType, int position, boolean nullable, boolean autoIncrement
    ) {}

    public record DiscoveryResult(List<String> schemas, List<TableMeta> tables) {}

    public static Connection open(
        String providerId, String codePrefix, String url, String user, String password
    ) {
        try {
            Connection connection = DriverManager.getConnection(url, user, password);
            connection.setAutoCommit(false);
            return connection;
        } catch (SQLException error) {
            throw OpenSqlSupport.classifySqlError(providerId, codePrefix, error);
        }
    }

    public static void testConnection(
        String providerId, String codePrefix, String url, String user, String password, int timeoutSec
    ) {
        try (Connection connection = open(providerId, codePrefix, url, user, password)) {
            if (!connection.isValid(Math.max(1, timeoutSec))) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.CONNECTION, codePrefix + "_UNREACHABLE", true,
                    providerId + " did not confirm a valid connection");
            }
        } catch (SQLException error) {
            throw OpenSqlSupport.classifySqlError(providerId, codePrefix, error);
        }
    }

    public static DiscoveryResult discover(
        String providerId, String codePrefix, String url, String user, String password
    ) {
        try (Connection connection = open(providerId, codePrefix, url, user, password)) {
            DatabaseMetaData meta = connection.getMetaData();
            Set<String> schemas = new LinkedHashSet<>();
            try (ResultSet rs = meta.getSchemas()) {
                while (rs.next()) {
                    String s = rs.getString("TABLE_SCHEM");
                    if (s != null && !s.isBlank()) schemas.add(s);
                }
            }
            List<TableMeta> tables = new ArrayList<>();
            String[] schemaTargets = schemas.isEmpty() ? new String[]{null} : schemas.toArray(String[]::new);
            for (String schema : schemaTargets) {
                try (ResultSet rs = meta.getTables(null, schema, "%", new String[]{"TABLE", "VIEW"})) {
                    while (rs.next()) {
                        String name = rs.getString("TABLE_NAME");
                        String type = rs.getString("TABLE_TYPE");
                        tables.add(new TableMeta(
                            schema == null ? "" : schema, name, type,
                            columns(meta, schema, name), primaryKeys(meta, schema, name)));
                    }
                }
            }
            return new DiscoveryResult(List.copyOf(schemas), List.copyOf(tables));
        } catch (SQLException error) {
            throw OpenSqlSupport.classifySqlError(providerId, codePrefix, error);
        }
    }

    private static List<ColumnMeta> columns(DatabaseMetaData meta, String schema, String table)
        throws SQLException {
        List<ColumnMeta> cols = new ArrayList<>();
        try (ResultSet rs = meta.getColumns(null, schema, table, "%")) {
            while (rs.next()) {
                cols.add(new ColumnMeta(
                    rs.getString("COLUMN_NAME"),
                    rs.getString("TYPE_NAME"),
                    rs.getInt("ORDINAL_POSITION"),
                    rs.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls,
                    "YES".equalsIgnoreCase(rs.getString("IS_AUTOINCREMENT"))));
            }
        }
        cols.sort(Comparator.comparingInt(ColumnMeta::position));
        return List.copyOf(cols);
    }

    private static List<String> primaryKeys(DatabaseMetaData meta, String schema, String table)
        throws SQLException {
        record PkPart(String col, int seq) {}
        List<PkPart> parts = new ArrayList<>();
        try (ResultSet rs = meta.getPrimaryKeys(null, schema, table)) {
            while (rs.next()) {
                parts.add(new PkPart(rs.getString("COLUMN_NAME"), rs.getInt("KEY_SEQ")));
            }
        }
        parts.sort(Comparator.comparingInt(PkPart::seq));
        return parts.stream().map(PkPart::col).toList();
    }

    public static List<Map<String, Object>> readPage(
        String providerId, String codePrefix, Connection connection,
        String pagedSql, ConnectorLifecycle.BatchLimit limit
    ) {
        try (PreparedStatement stmt = connection.prepareStatement(pagedSql);
             ResultSet rs = stmt.executeQuery()) {
            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();
            List<Map<String, Object>> rows = new ArrayList<>();
            int bytes = 0;
            while (rs.next() && rows.size() < limit.maxRecords()) {
                LinkedHashMap<String, Object> row = new LinkedHashMap<>();
                int rowBytes = 0;
                for (int i = 1; i <= colCount; i++) {
                    Object value = rs.getObject(i);
                    row.put(meta.getColumnLabel(i), value);
                    rowBytes = checkedAdd(providerId, codePrefix, rowBytes, serializedSize(value));
                }
                if (rowBytes > limit.maxBytes()) {
                    throw new ConnectorException(
                        ConnectorException.ErrorCategory.DATA, codePrefix + "_RECORD_TOO_LARGE",
                        false, providerId + " record exceeds batch byte limit");
                }
                int nextBytes = checkedAdd(providerId, codePrefix, bytes, rowBytes);
                if (nextBytes > limit.maxBytes() && !rows.isEmpty()) break;
                bytes = nextBytes;
                rows.add(row);
            }
            return List.copyOf(rows);
        } catch (SQLException error) {
            throw OpenSqlSupport.classifySqlError(providerId, codePrefix, error);
        }
    }

    private static int checkedAdd(String providerId, String codePrefix, int a, int b) {
        try {
            return Math.addExact(a, b);
        } catch (ArithmeticException error) {
            throw new ConnectorException(
                ConnectorException.ErrorCategory.DATA, codePrefix + "_BATCH_TOO_LARGE",
                false, providerId + " batch byte size overflowed");
        }
    }

    public static int serializedSize(Object value) {
        if (value == null) return 4;
        if (value instanceof byte[] raw) return raw.length;
        return value.toString().getBytes(StandardCharsets.UTF_8).length;
    }
}
