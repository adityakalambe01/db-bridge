package com.innodaredevil.dbbridge.migration;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;
import org.bson.types.Decimal128;

/**
 * Infers PostgreSQL column names and types from MongoDB documents, handles
 * schema drift via safe type widening, and builds parameterized upsert batches.
 */
final class MongoColumnMapper {
    private static final JsonWriterSettings JSON_SETTINGS =
        JsonWriterSettings.builder().outputMode(JsonMode.RELAXED).build();

    private MongoColumnMapper() {}

    static Map<String, String> loadExistingColumns(
        Connection pg, String schema, String table
    ) throws SQLException {
        Map<String, String> existing = new LinkedHashMap<>();
        DatabaseMetaData meta = pg.getMetaData();
        try (ResultSet rs = meta.getColumns(null, schema, table, null)) {
            while (rs.next()) {
                String col = rs.getString("COLUMN_NAME");
                int jdbcType = rs.getInt("DATA_TYPE");
                String typeName = rs.getString("TYPE_NAME");
                existing.put(col, fromJdbcType(jdbcType, typeName));
            }
        }
        return existing;
    }

    static void ensureTableAndColumns(
        Connection pg,
        String schema,
        String table,
        Map<String, String> currentColumns,
        List<Map<String, Object>> batch
    ) throws SQLException {
        String createSql = "CREATE TABLE IF NOT EXISTS \"" + schema + "\".\"" + table + "\" ("
            + "\"_id\" TEXT PRIMARY KEY, "
            + "\"_migrated_at\" TIMESTAMPTZ NOT NULL DEFAULT NOW())";
        try (Statement st = pg.createStatement()) {
            st.execute(createSql);
        }

        if (currentColumns.isEmpty()) {
            currentColumns.putAll(loadExistingColumns(pg, schema, table));
        }

        Map<String, String> additions = new LinkedHashMap<>();
        Map<String, String> widenings = new LinkedHashMap<>();

        for (Map<String, Object> record : batch) {
            for (Map.Entry<String, Object> entry : record.entrySet()) {
                String rawKey = entry.getKey();
                if ("_id".equals(rawKey) || "_migrated_at".equals(rawKey)) continue;
                String col = safeColumnName(rawKey);
                String inferred = inferType(entry.getValue());
                String prev = currentColumns.get(col);
                if (prev == null) {
                    currentColumns.put(col, inferred);
                    additions.put(col, inferred);
                } else {
                    String merged = widenType(prev, inferred);
                    if (!merged.equals(prev)) {
                        currentColumns.put(col, merged);
                        widenings.put(col, merged);
                    }
                }
            }
        }

        try (Statement st = pg.createStatement()) {
            for (var add : additions.entrySet()) {
                st.execute("ALTER TABLE \"" + schema + "\".\"" + table
                    + "\" ADD COLUMN IF NOT EXISTS \"" + add.getKey() + "\" " + add.getValue());
            }
            for (var widen : widenings.entrySet()) {
                st.execute("ALTER TABLE \"" + schema + "\".\"" + table
                    + "\" ALTER COLUMN \"" + widen.getKey() + "\" TYPE " + widen.getValue()
                    + " USING \"" + widen.getKey() + "\"::" + widen.getValue());
            }
        }
    }

    static int writeTypedBatch(
        Connection pg,
        String schema,
        String table,
        Map<String, String> columns,
        List<Map<String, Object>> batch
    ) throws SQLException {
        List<String> dataCols = columns.keySet().stream()
            .filter(c -> !"_id".equals(c) && !"_migrated_at".equals(c))
            .toList();

        StringBuilder insertCols = new StringBuilder("\"_id\"");
        StringBuilder placeholders = new StringBuilder("?");
        StringBuilder updates = new StringBuilder("\"_migrated_at\" = NOW()");

        for (String col : dataCols) {
            insertCols.append(", \"").append(col).append('"');
            String type = columns.get(col);
            placeholders.append("JSONB".equals(type) ? ", ?::jsonb" : ", ?");
            updates.append(", \"").append(col).append("\" = EXCLUDED.\"").append(col).append('"');
        }
        insertCols.append(", \"_migrated_at\"");
        placeholders.append(", NOW()");

        String sql = "INSERT INTO \"" + schema + "\".\"" + table + "\" (" + insertCols + ") "
            + "VALUES (" + placeholders + ") "
            + "ON CONFLICT (\"_id\") DO UPDATE SET " + updates;

        int failed = 0;
        try (PreparedStatement ps = pg.prepareStatement(sql)) {
            for (Map<String, Object> record : batch) {
                try {
                    Map<String, Object> normalized = new LinkedHashMap<>();
                    for (var entry : record.entrySet()) {
                        normalized.put(safeColumnName(entry.getKey()), entry.getValue());
                    }
                    Object rawId = record.get("_id");
                    String id = rawId == null ? UUID.randomUUID().toString() : rawId.toString();
                    ps.setString(1, id);
                    int idx = 2;
                    for (String col : dataCols) {
                        bindValue(ps, idx++, columns.get(col), normalized.get(col));
                    }
                    ps.addBatch();
                } catch (RuntimeException err) {
                    failed++;
                }
            }
            ps.executeBatch();
        }
        return failed;
    }

    private static void bindValue(
        PreparedStatement ps, int index, String type, Object value
    ) throws SQLException {
        if (value == null) {
            ps.setNull(index, "JSONB".equals(type) ? Types.OTHER : Types.NULL);
            return;
        }
        switch (type) {
            case "BIGINT" -> {
                if (value instanceof Number n) ps.setLong(index, n.longValue());
                else ps.setLong(index, Long.parseLong(value.toString().trim()));
            }
            case "DOUBLE PRECISION" -> {
                if (value instanceof Decimal128 d) ps.setDouble(index, d.doubleValue());
                else if (value instanceof Number n) ps.setDouble(index, n.doubleValue());
                else ps.setDouble(index, Double.parseDouble(value.toString().trim()));
            }
            case "BOOLEAN" -> {
                if (value instanceof Boolean b) ps.setBoolean(index, b);
                else ps.setBoolean(index, Boolean.parseBoolean(value.toString().trim()));
            }
            case "TIMESTAMPTZ" -> {
                if (value instanceof Date d) ps.setTimestamp(index, Timestamp.from(d.toInstant()));
                else if (value instanceof Instant i) ps.setTimestamp(index, Timestamp.from(i));
                else ps.setTimestamp(index, Timestamp.from(Instant.parse(value.toString().trim())));
            }
            case "JSONB" -> ps.setString(index, toJson(value));
            default -> ps.setString(index, toText(value));
        }
    }

    private static String toJson(Object value) {
        if (value instanceof Document doc) return doc.toJson(JSON_SETTINGS);
        if (value instanceof Map<?, ?> map) {
            Document doc = new Document();
            map.forEach((k, v) -> doc.put(String.valueOf(k), v));
            return doc.toJson(JSON_SETTINGS);
        }
        return new Document("v", value).toJson(JSON_SETTINGS)
            .replaceFirst("^\\{\"v\":\\s*", "").replaceFirst("\\}$", "");
    }

    private static String toText(Object value) {
        if (value instanceof Map<?, ?> || value instanceof List<?>) return toJson(value);
        if (value instanceof Date d) return d.toInstant().toString();
        return value.toString();
    }

    static String inferType(Object value) {
        if (value == null) return "TEXT";
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return "BIGINT";
        }
        if (value instanceof Double || value instanceof Float || value instanceof BigDecimal || value instanceof Decimal128) {
            return "DOUBLE PRECISION";
        }
        if (value instanceof Boolean) return "BOOLEAN";
        if (value instanceof Date || value instanceof Instant) return "TIMESTAMPTZ";
        if (value instanceof Map<?, ?> || value instanceof List<?>) return "JSONB";
        return "TEXT";
    }

    static String widenType(String a, String b) {
        if (a.equals(b)) return a;
        if (("BIGINT".equals(a) && "DOUBLE PRECISION".equals(b))
            || ("DOUBLE PRECISION".equals(a) && "BIGINT".equals(b))) {
            return "DOUBLE PRECISION";
        }
        return "TEXT";
    }

    private static String fromJdbcType(int jdbcType, String typeName) {
        if (typeName != null && typeName.equalsIgnoreCase("jsonb")) return "JSONB";
        return switch (jdbcType) {
            case Types.BIGINT, Types.INTEGER, Types.SMALLINT, Types.TINYINT -> "BIGINT";
            case Types.DOUBLE, Types.FLOAT, Types.REAL, Types.NUMERIC, Types.DECIMAL -> "DOUBLE PRECISION";
            case Types.BOOLEAN, Types.BIT -> "BOOLEAN";
            case Types.TIMESTAMP, Types.TIMESTAMP_WITH_TIMEZONE -> "TIMESTAMPTZ";
            default -> "TEXT";
        };
    }

    static String safeColumnName(String raw) {
        String cleaned = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9_]", "_");
        if (cleaned.isEmpty()) return "col_unnamed";
        if (Character.isDigit(cleaned.charAt(0))) cleaned = "c_" + cleaned;
        return cleaned.length() > 63 ? cleaned.substring(0, 63) : cleaned;
    }
}
