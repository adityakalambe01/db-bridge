package com.innodaredevil.dbbridge.engine.nosql2sql;

import com.innodaredevil.dbbridge.engine.nosql2sql.DocumentShapeProfile.FieldProfile;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;

/**
 * Bounded streaming profiler for heterogeneous document collections.
 * Distinguishes absent fields from explicit nulls and bounds scan count and nesting depth.
 */
public final class DocumentShapeProfiler {
    private static final int DEFAULT_MAX_DEPTH = 12;

    private DocumentShapeProfiler() {}

    public static DocumentShapeProfile profile(
        String sourceProvider,
        String namespace,
        String collection,
        Iterable<Map<String, Object>> documents,
        int maxDocuments
    ) {
        if (maxDocuments <= 0) {
            throw new IllegalArgumentException("maxDocuments must be >= 1");
        }
        Map<String, MutableField> stats = new TreeMap<>();
        long scanned = 0;
        boolean hitLimit = false;
        long truncated = 0;
        List<String> warnings = new ArrayList<>();

        for (Map<String, Object> doc : documents) {
            if (scanned >= maxDocuments) {
                hitLimit = true;
                break;
            }
            scanned++;
            if (doc == null) {
                truncated++;
                continue;
            }
            Set<String> seenInDoc = new LinkedHashSet<>();
            visitObject("", doc, 0, seenInDoc, stats, warnings);
            for (String path : seenInDoc) {
                stats.get(path).presentCount++;
            }
        }

        if (hitLimit) {
            warnings.add("Sample limit (" + maxDocuments + ") reached; inference is approximate "
                + "and unseen document shapes may exist.");
        }

        Map<String, FieldProfile> frozen = new LinkedHashMap<>();
        for (var entry : stats.entrySet()) {
            MutableField m = entry.getValue();
            long absent = Math.max(0, scanned - m.presentCount);
            frozen.put(entry.getKey(), new FieldProfile(
                entry.getKey(),
                m.presentCount,
                m.nullCount,
                absent,
                Set.copyOf(m.observedTypes),
                Set.copyOf(m.arrayElementTypes),
                m.hasNestedObjects,
                m.hasArrays
            ));
        }

        return new DocumentShapeProfile(
            DocumentShapeProfile.CURRENT_VERSION,
            sourceProvider,
            namespace,
            collection,
            scanned,
            !hitLimit,
            hitLimit,
            truncated,
            frozen,
            warnings
        );
    }

    @SuppressWarnings("unchecked")
    private static void visitObject(
        String prefix,
        Map<String, Object> obj,
        int depth,
        Set<String> seenInDoc,
        Map<String, MutableField> stats,
        List<String> warnings
    ) {
        if (depth > DEFAULT_MAX_DEPTH) {
            warnings.add("Max nesting depth (" + DEFAULT_MAX_DEPTH + ") exceeded at path '" + prefix + "'");
            return;
        }
        for (var entry : obj.entrySet()) {
            String path = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            MutableField field = stats.computeIfAbsent(path, k -> new MutableField());
            seenInDoc.add(path);
            Object value = entry.getValue();
            if (value == null) {
                field.nullCount++;
                field.observedTypes.add("null");
            } else if (value instanceof Map<?, ?> nested) {
                field.hasNestedObjects = true;
                field.observedTypes.add("object");
                visitObject(path, (Map<String, Object>) nested, depth + 1, seenInDoc, stats, warnings);
            } else if (value instanceof List<?> list) {
                field.hasArrays = true;
                field.observedTypes.add("array");
                for (Object item : list) {
                    field.arrayElementTypes.add(classifyType(item));
                }
            } else {
                field.observedTypes.add(classifyType(value));
            }
        }
    }

    public static String classifyType(Object value) {
        if (value == null) return "null";
        if (value instanceof ObjectId) return "objectId";
        if (value instanceof Decimal128 || value instanceof BigDecimal) return "decimal";
        if (value instanceof Integer || value instanceof Short || value instanceof Byte) return "int32";
        if (value instanceof Long) return "int64";
        if (value instanceof Double || value instanceof Float) return "double";
        if (value instanceof Boolean) return "boolean";
        if (value instanceof String) return "string";
        if (value instanceof Date || value instanceof java.time.Instant) return "timestamp";
        if (value instanceof Binary || value instanceof byte[]) return "binary";
        if (value instanceof Map<?, ?>) return "object";
        if (value instanceof List<?>) return "array";
        return value.getClass().getSimpleName();
    }

    private static final class MutableField {
        long presentCount;
        long nullCount;
        boolean hasNestedObjects;
        boolean hasArrays;
        final Set<String> observedTypes = new TreeSet<>();
        final Set<String> arrayElementTypes = new TreeSet<>();
    }
}
