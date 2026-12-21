package com.innodaredevil.dbbridge.engine.nosql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollectionCopyRule;
import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollisionPolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.BulkWriteCancellation;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Container-backed MongoDB -> MongoDB integration test verifying separate source/target
 * instances, BSON type fidelity, commit-only checkpoints, and idempotent re-run.
 */
@Testcontainers(disabledWithoutDocker = true)
class MongoToMongoIntegrationTest {
    @Container
    static final MongoDBContainer SOURCE = new MongoDBContainer("mongo:7.0");
    @Container
    static final MongoDBContainer TARGET = new MongoDBContainer("mongo:7.0");

    @Test
    void copiesDocumentsBetweenSeparateMongoInstancesAndResumesIdempotently() {
        ObjectId id1 = new ObjectId();
        ObjectId id2 = new ObjectId();
        try (MongoClient src = MongoClients.create(SOURCE.getReplicaSetUrl());
             MongoClient dst = MongoClients.create(TARGET.getReplicaSetUrl())) {
            src.getDatabase("src_app").getCollection("orders").insertMany(List.of(
                new Document("_id", id1).append("amount", new Decimal128(new BigDecimal("15.75"))).append("note", null),
                new Document("_id", id2).append("amount", new Decimal128(new BigDecimal("99.00")))));

            DocumentCopyConfig config = new DocumentCopyConfig(
                1, "src_app", "dst_app",
                List.of(new CollectionCopyRule("orders", "orders_copy", true, null)),
                CollisionPolicy.UPSERT, false, false, false, 1);

            AtomicInteger checkpoints = new AtomicInteger();
            var first = MongoDocumentCopyExecutor.copy(
                src, dst, config, new BulkWriteCancellation(),
                (coll, count, lastId) -> checkpoints.incrementAndGet());
            assertEquals(1, first.size());
            assertEquals(2L, first.get(0).succeeded());
            assertFalse(first.get(0).cancelled());
            assertEquals(2, checkpoints.get());

            // Idempotent re-run must not duplicate documents
            var rerun = MongoDocumentCopyExecutor.copy(
                src, dst, config, new BulkWriteCancellation(), null);
            assertEquals(2L, rerun.get(0).succeeded());
            var targetColl = dst.getDatabase("dst_app").getCollection("orders_copy");
            assertEquals(2L, targetColl.countDocuments());
            Document copied = targetColl.find(new Document("_id", id1)).first();
            assertNotNull(copied);
            assertEquals(new Decimal128(new BigDecimal("15.75")), copied.get("amount"));
            assertFalse(!copied.containsKey("note"));
        }
    }
}
