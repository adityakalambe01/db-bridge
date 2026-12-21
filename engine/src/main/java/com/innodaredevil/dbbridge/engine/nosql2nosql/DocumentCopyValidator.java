package com.innodaredevil.dbbridge.engine.nosql2nosql;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bson.Document;

/**
 * Validates copied documents by comparing counts, _id sets, and SHA-256 hashes of
 * selected fields between source and target samples.
 */
public final class DocumentCopyValidator {
    private DocumentCopyValidator() {}

    public record CopyValidationResult(
        long sourceCount,
        long targetCount,
        long missingIds,
        long mismatchedHashes,
        boolean passed,
        List<String> sampleIssues
    ) {}

    public static CopyValidationResult validate(
        Iterable<Document> sourceDocs,
        Iterable<Document> targetDocs,
        List<String> hashedFields
    ) {
        Map<String, String> sourceHashes = indexHashes(sourceDocs, hashedFields);
        Map<String, String> targetHashes = indexHashes(targetDocs, hashedFields);

        long missing = 0;
        long mismatched = 0;
        List<String> issues = new ArrayList<>();
        for (var entry : sourceHashes.entrySet()) {
            String targetHash = targetHashes.get(entry.getKey());
            if (targetHash == null) {
                missing++;
                if (issues.size() < 10) {
                    issues.add("Missing target _id=" + entry.getKey());
                }
            } else if (!entry.getValue().equals(targetHash)) {
                mismatched++;
                if (issues.size() < 10) {
                    issues.add("Field hash mismatch for _id=" + entry.getKey());
                }
            }
        }
        boolean passed = sourceHashes.size() == targetHashes.size() && missing == 0 && mismatched == 0;
        return new CopyValidationResult(
            sourceHashes.size(), targetHashes.size(), missing, mismatched, passed, List.copyOf(issues));
    }

    private static Map<String, String> indexHashes(Iterable<Document> docs, List<String> fields) {
        Map<String, String> map = new LinkedHashMap<>();
        for (Document doc : docs) {
            String id = String.valueOf(doc.get("_id"));
            Map<String, Object> selected = new TreeMap<>();
            for (String field : fields) {
                if (doc.containsKey(field)) {
                    selected.put(field, doc.get(field));
                }
            }
            map.put(id, sha256(selected.toString()));
        }
        return map;
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }
}
