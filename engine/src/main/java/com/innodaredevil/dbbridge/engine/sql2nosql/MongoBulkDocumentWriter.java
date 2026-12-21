package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.innodaredevil.dbbridge.engine.sql2nosql.BulkWriteOutcome.ItemFailure;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.DuplicatePolicy;
import com.mongodb.MongoBulkWriteException;
import com.mongodb.bulk.BulkWriteError;
import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.BulkWriteOptions;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.InsertOneModel;
import com.mongodb.client.model.ReplaceOneModel;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.WriteModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bson.Document;

/**
 * Bounded MongoDB bulk writer with explicit ordered/unordered mode, duplicate policy,
 * item-level failure parsing, and row-value redaction.
 */
public final class MongoBulkDocumentWriter {
    private static final int DUPLICATE_KEY_CODE = 11000;
    private static final Set<Integer> RETRIABLE_CODES = Set.of(6, 7, 89, 91, 189, 9001, 10107, 11600, 11602, 13435, 13436);

    private MongoBulkDocumentWriter() {}

    public static BulkWriteOutcome write(
        MongoCollection<Document> collection,
        List<Document> documents,
        DuplicatePolicy duplicatePolicy,
        boolean ordered
    ) {
        if (documents == null || documents.isEmpty()) {
            return new BulkWriteOutcome(0, 0, 0, 0, 0, List.of());
        }
        List<WriteModel<Document>> models = buildModels(documents, duplicatePolicy);
        BulkWriteOptions options = new BulkWriteOptions().ordered(ordered);
        try {
            BulkWriteResult result = collection.bulkWrite(models, options);
            int succeeded = result.getInsertedCount() + result.getModifiedCount() + result.getUpserts().size();
            if (duplicatePolicy == DuplicatePolicy.UPSERT && succeeded < documents.size()) {
                succeeded = result.getMatchedCount() + result.getUpserts().size();
            }
            return new BulkWriteOutcome(documents.size(), succeeded, 0, 0, 0, List.of());
        } catch (MongoBulkWriteException error) {
            return parseBulkException(documents, duplicatePolicy, error);
        }
    }

    static List<WriteModel<Document>> buildModels(
        List<Document> documents,
        DuplicatePolicy duplicatePolicy
    ) {
        List<WriteModel<Document>> models = new ArrayList<>(documents.size());
        ReplaceOptions upsert = new ReplaceOptions().upsert(true);
        for (Document doc : documents) {
            if (duplicatePolicy == DuplicatePolicy.UPSERT) {
                Object id = doc.get("_id");
                models.add(new ReplaceOneModel<>(Filters.eq("_id", id), doc, upsert));
            } else {
                models.add(new InsertOneModel<>(doc));
            }
        }
        return models;
    }

    static BulkWriteOutcome parseBulkException(
        List<Document> documents,
        DuplicatePolicy duplicatePolicy,
        MongoBulkWriteException error
    ) {
        BulkWriteResult result = error.getWriteResult();
        int succeeded = result.getInsertedCount() + result.getModifiedCount() + result.getUpserts().size();
        int skipped = 0;
        int failed = 0;
        int retriable = 0;
        List<ItemFailure> failures = new ArrayList<>();

        for (BulkWriteError itemError : error.getWriteErrors()) {
            int idx = itemError.getIndex();
            int code = itemError.getCode();
            String safeId = safeId(documents, idx);
            if (code == DUPLICATE_KEY_CODE && duplicatePolicy == DuplicatePolicy.SKIP) {
                skipped++;
                continue;
            }
            boolean isRetriable = isRetriableCode(code);
            if (isRetriable) {
                retriable++;
            } else {
                failed++;
            }
            failures.add(new ItemFailure(idx, safeId, code, isRetriable, redactMessage(code)));
        }
        return new BulkWriteOutcome(documents.size(), succeeded, skipped, failed, retriable, failures);
    }

    public static boolean isRetriableCode(int code) {
        return RETRIABLE_CODES.contains(code);
    }

    private static String safeId(List<Document> docs, int index) {
        if (index < 0 || index >= docs.size()) {
            return "unknown";
        }
        Object id = docs.get(index).get("_id");
        return id == null ? "null" : String.valueOf(id);
    }

    private static String redactMessage(int code) {
        if (code == DUPLICATE_KEY_CODE) {
            return "Duplicate target _id (row payload redacted)";
        }
        return "Bulk write error code=" + code + " (row payload redacted)";
    }
}
