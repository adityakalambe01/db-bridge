package com.innodaredevil.dbbridge.engine.nosql2sql;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.engine.nosql2sql.ShapeEvolutionGuard.UnknownFieldPolicy;
import com.innodaredevil.dbbridge.engine.planning.DialectQuoter;
import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;

/**
 * Streams heterogeneous documents into a target SQL table using parameterized
 * statements and connector-owned identifier quoting. Never silently drops unseen fields.
 */
public final class DocumentToSqlLoader {
    private static final ObjectMapper JSON = new ObjectMapper();

    private DocumentToSqlLoader() {}

    public record LoadOutcome(
        long documentsRead,
        long rowsInserted,
        long quarantined,
        List<String> quarantineReasons,
        List<String> warnings
    ) {}

    public static LoadOutcome load(
        Connection connection,
        String targetProvider,
        DocumentShapeProfile profile,
        TableDefinition targetTable,
        Iterable<Document> documents,
        UnknownFieldPolicy unknownPolicy,
        int batchSize
    ) throws SQLException {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be >= 1");
        }
        String insertSql = buildInsertSql(targetProvider, targetTable);
        long read = 0;
        long inserted = 0;
        long quarantined = 0;
        List<String> reasons = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<ColumnDefinition> columns = targetTable.columns();
        boolean hasOverflow = targetTable.hasColumn("overflow_json");

        try (PreparedStatement stmt = connection.prepareStatement(insertSql)) {
            int inBatch = 0;
            for (Document doc : documents) {
                read++;
                String sourceId = safeSourceId(doc);
                var check = ShapeEvolutionGuard.check(profile, doc, unknownPolicy);
                if (!check.conforming()) {
                    if (unknownPolicy == UnknownFieldPolicy.FAIL_JOB) {
                        throw new IllegalArgumentException(
                            "Shape evolution detected on record " + sourceId
                                + ": unseen=" + check.unseenPaths() + ", drifts=" + check.typeDrifts());
                    }
                    if (unknownPolicy == UnknownFieldPolicy.QUARANTINE_RECORD) {
                        quarantined++;
                        reasons.add(sourceId + ": unseen=" + check.unseenPaths() + ", drifts=" + check.typeDrifts());
                        continue;
                    }
                    if (!hasOverflow) {
                        throw new IllegalStateException(
                            "JSON_OVERFLOW_COLUMN selected but target table has no overflow_json column");
                    }
                }
                bindRow(stmt, columns, doc, sourceId, check.unseenPaths(), warnings);
                stmt.addBatch();
                inBatch++;
                if (inBatch >= batchSize) {
                    inserted += sumCounts(stmt.executeBatch());
                    inBatch = 0;
                }
            }
            if (inBatch > 0) {
                inserted += sumCounts(stmt.executeBatch());
            }
        }
        return new LoadOutcome(read, inserted, quarantined, List.copyOf(reasons), List.copyOf(warnings));
    }

    static String buildInsertSql(String targetProvider, TableDefinition table) {
        List<String> quotedCols = new ArrayList<>(table.columns().size());
        List<String> placeholders = new ArrayList<>(table.columns().size());
        for (ColumnDefinition col : table.columns()) {
            quotedCols.add(DialectQuoter.quote(targetProvider, col.name()));
            placeholders.add("?");
        }
        String tableRef = DialectQuoter.qualify(targetProvider, table.namespace(), table.name());
        return "INSERT INTO " + tableRef
            + " (" + String.join(", ", quotedCols) + ")"
            + " VALUES (" + String.join(", ", placeholders) + ")";
    }

    private static void bindRow(
        PreparedStatement stmt,
        List<ColumnDefinition> columns,
        Document doc,
        String sourceId,
        List<String> unseenPaths,
        List<String> warnings
    ) throws SQLException {
        for (int i = 0; i < columns.size(); i++) {
            ColumnDefinition col = columns.get(i);
            String name = col.name();
            if ("source_id".equals(name)) {
                stmt.setString(i + 1, sourceId);
            } else if ("overflow_json".equals(name)) {
                Map<String, Object> overflow = new LinkedHashMap<>();
                for (String path : unseenPaths) {
                    overflow.put(path, doc.get(path));
                }
                stmt.setString(i + 1, overflow.isEmpty() ? null : toJson(overflow));
            } else {
                String sourcePath = col.vendorMetadata().getOrDefault("source_path", name);
                Object raw = doc.get(sourcePath);
                stmt.setObject(i + 1, normalizeValue(raw, warnings, sourcePath));
            }
        }
    }

    private static Object normalizeValue(Object raw, List<String> warnings, String path) {
        if (raw == null) return null;
        if (raw instanceof ObjectId oid) return oid.toHexString();
        if (raw instanceof Decimal128 dec) return dec.bigDecimalValue();
        if (raw instanceof java.util.Date date) return new java.sql.Timestamp(date.getTime());
        if (raw instanceof org.bson.types.Binary bin) return bin.getData();
        if (raw instanceof Map<?, ?> || raw instanceof List<?>) {
            warnings.add("Structured value on '" + path + "' serialized as JSON text");
            return toJson(raw);
        }
        return raw;
    }

    private static String safeSourceId(Document doc) {
        Object id = doc.get("_id");
        if (id == null) return "missing-id";
        if (id instanceof ObjectId oid) return oid.toHexString();
        return String.valueOf(id);
    }

    private static String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Failed to serialize overflow/nested value as JSON", error);
        }
    }

    private static long sumCounts(int[] counts) {
        long total = 0;
        for (int c : counts) {
            if (c >= 0) total += c;
            else if (c == PreparedStatement.SUCCESS_NO_INFO) total += 1;
        }
        return total;
    }
}
