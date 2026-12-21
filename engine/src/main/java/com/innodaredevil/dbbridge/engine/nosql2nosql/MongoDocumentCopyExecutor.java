package com.innodaredevil.dbbridge.engine.nosql2nosql;

import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollectionCopyRule;
import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollisionPolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.BulkWriteCancellation;
import com.innodaredevil.dbbridge.engine.sql2nosql.BulkWriteOutcome;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.DuplicatePolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.MongoBulkDocumentWriter;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.model.Sorts;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;

/**
 * Bounded cursor-to-bulk MongoDB document copy executor with stable _id ordering,
 * cooperative cancellation, and commit-only checkpoint callbacks.
 */
public final class MongoDocumentCopyExecutor {
    private MongoDocumentCopyExecutor() {}

    public record CopyResult(
        String sourceCollection,
        String targetCollection,
        long documentsRead,
        long succeeded,
        long skipped,
        long failed,
        long retriable,
        boolean cancelled,
        List<String> skippedMetadata
    ) {}

    public static List<CopyResult> copy(
        MongoClient sourceClient,
        MongoClient targetClient,
        DocumentCopyConfig config,
        BulkWriteCancellation cancellation,
        BulkWriteCancellation.CheckpointCallback checkpoint
    ) {
        List<CopyResult> results = new ArrayList<>();
        var srcDb = sourceClient.getDatabase(config.sourceDatabase());
        var dstDb = targetClient.getDatabase(config.targetDatabase());
        DuplicatePolicy dupPolicy = toDuplicatePolicy(config.collisionPolicy());

        for (CollectionCopyRule rule : config.collections()) {
            if (!rule.included()) {
                continue;
            }
            MongoCollection<Document> src = srcDb.getCollection(rule.sourceCollection());
            MongoCollection<Document> dst = dstDb.getCollection(rule.targetCollection());
            Document filter = (rule.filterJson() == null || rule.filterJson().isBlank())
                ? new Document() : Document.parse(rule.filterJson());
            results.add(copyCollection(src, dst, rule, filter, dupPolicy, config, cancellation, checkpoint));
        }
        return List.copyOf(results);
    }

    private static CopyResult copyCollection(
        MongoCollection<Document> src,
        MongoCollection<Document> dst,
        CollectionCopyRule rule,
        Document filter,
        DuplicatePolicy dupPolicy,
        DocumentCopyConfig config,
        BulkWriteCancellation cancellation,
        BulkWriteCancellation.CheckpointCallback checkpoint
    ) {
        long read = 0;
        long succeeded = 0;
        long skipped = 0;
        long failed = 0;
        long retriable = 0;
        boolean cancelled = false;
        List<Document> batch = new ArrayList<>(config.batchSize());

        try (MongoCursor<Document> cursor = src.find(filter)
            .sort(Sorts.ascending("_id"))
            .batchSize(config.batchSize())
            .iterator()) {
            while (cursor.hasNext()) {
                if (cancellation != null && cancellation.isCancelled()) {
                    cancelled = true;
                    break;
                }
                batch.add(cursor.next());
                read++;
                if (batch.size() >= config.batchSize()) {
                    BulkWriteOutcome out = MongoBulkDocumentWriter.write(dst, batch, dupPolicy, false);
                    succeeded += out.succeeded();
                    skipped += out.skipped();
                    failed += out.failed();
                    retriable += out.retriable();
                    if (checkpoint != null && out.fullySucceeded()) {
                        checkpoint.onBatchCommitted(rule.targetCollection(), succeeded, batch.get(batch.size() - 1).get("_id"));
                    }
                    batch.clear();
                }
            }
        }
        if (!cancelled && !batch.isEmpty()) {
            BulkWriteOutcome out = MongoBulkDocumentWriter.write(dst, batch, dupPolicy, false);
            succeeded += out.succeeded();
            skipped += out.skipped();
            failed += out.failed();
            retriable += out.retriable();
            if (checkpoint != null && out.fullySucceeded()) {
                checkpoint.onBatchCommitted(rule.targetCollection(), succeeded, batch.get(batch.size() - 1).get("_id"));
            }
        }
        return new CopyResult(
            rule.sourceCollection(), rule.targetCollection(), read,
            succeeded, skipped, failed, retriable, cancelled, config.skippedSourceOnlyMetadata());
    }

    private static DuplicatePolicy toDuplicatePolicy(CollisionPolicy policy) {
        return switch (policy) {
            case FAIL -> DuplicatePolicy.FAIL;
            case SKIP -> DuplicatePolicy.SKIP;
            case UPSERT, REPLACE -> DuplicatePolicy.UPSERT;
        };
    }
}
