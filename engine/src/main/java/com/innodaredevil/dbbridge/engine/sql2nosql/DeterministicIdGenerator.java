package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.IdStrategy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Generates deterministic target document IDs for scalar and composite relational keys.
 */
public final class DeterministicIdGenerator {
    private DeterministicIdGenerator() {}

    public static Object generateId(
        String tableQualifier,
        List<String> keyColumns,
        IdStrategy strategy,
        Map<String, Object> row
    ) {
        if (strategy == IdStrategy.GENERATED_UUID) {
            return UUID.randomUUID().toString();
        }
        if (keyColumns == null || keyColumns.isEmpty()) {
            throw new IllegalArgumentException(
                "Source key columns are required for strategy " + strategy + " on " + tableQualifier);
        }
        if (strategy == IdStrategy.SCALAR_KEY) {
            if (keyColumns.size() != 1) {
                throw new IllegalArgumentException(
                    "SCALAR_KEY requires exactly 1 key column on " + tableQualifier);
            }
            Object value = row.get(keyColumns.get(0));
            if (value == null) {
                throw new IllegalArgumentException(
                    "Null key value for column " + keyColumns.get(0) + " on " + tableQualifier);
            }
            return value;
        }
        String canonical = canonicalCompositeKey(tableQualifier, keyColumns, row);
        if (strategy == IdStrategy.COMPOSITE_STRING) {
            return canonical;
        }
        return sha256Hex(canonical);
    }

    public static String canonicalCompositeKey(
        String tableQualifier,
        List<String> keyColumns,
        Map<String, Object> row
    ) {
        StringBuilder out = new StringBuilder();
        out.append(escape(tableQualifier));
        for (String col : keyColumns) {
            if (!row.containsKey(col) || row.get(col) == null) {
                throw new IllegalArgumentException(
                    "Missing or null composite key column '" + col + "' on " + tableQualifier);
            }
            out.append('|').append(escape(col)).append('=').append(escape(String.valueOf(row.get(col))));
        }
        return out.toString();
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("|", "\\|").replace("=", "\\=");
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", error);
        }
    }
}
