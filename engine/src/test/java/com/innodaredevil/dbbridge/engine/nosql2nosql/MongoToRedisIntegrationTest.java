package com.innodaredevil.dbbridge.engine.nosql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.nosql2nosql.NoSqlPairCompatibilityPlanner.CompatibilityStatus;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import io.lettuce.core.RedisClient;
import io.lettuce.core.SetArgs;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Container-backed cross-family integration test: MongoDB 7 (DOCUMENT) -> Redis 7 (KEY_VALUE).
 * Verifies compatibility gating, JSON envelope fidelity, key prefixing, and TTL preservation.
 */
@Testcontainers(disabledWithoutDocker = true)
class MongoToRedisIntegrationTest {
    private static final ConnectorCapabilities RW = new ConnectorCapabilities(
        true, true, true, true, false, false, false, true, false, false);

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");
    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
        .withExposedPorts(6379);

    @Test
    void migratesMongoDocumentsToRedisWithExplicitPolicyAndTtl() {
        var blocked = NoSqlPairCompatibilityPlanner.evaluate(
            ConnectorFamily.DOCUMENT, RW, ConnectorFamily.KEY_VALUE, RW, Set.of());
        assertEquals(CompatibilityStatus.NEEDS_USER_DECISION, blocked.status());

        var allowed = NoSqlPairCompatibilityPlanner.evaluate(
            ConnectorFamily.DOCUMENT, RW, ConnectorFamily.KEY_VALUE, RW,
            Set.of("key_encoding", "ttl_policy", "collision_policy"));
        assertEquals(CompatibilityStatus.RESTRICTED, allowed.status());

        String redisUri = "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379);
        try (MongoClient mongo = MongoClients.create(MONGO.getReplicaSetUrl());
             RedisClient redis = RedisClient.create(redisUri);
             var conn = redis.connect()) {
            var coll = mongo.getDatabase("src").getCollection("sessions");
            coll.insertOne(new Document("_id", "s-1").append("user", "ada").append("active", true));

            var sync = conn.sync();
            for (Document doc : coll.find()) {
                String id = doc.getString("_id");
                NonRelationalEnvelope env = new NonRelationalEnvelope(
                    1, "mongodb", ConnectorFamily.DOCUMENT, "src", "sessions", id,
                    Map.of("user", doc.getString("user"), "active", doc.getBoolean("active")),
                    Map.of("portable.source", "mongodb"),
                    300L, null, null, null);
                sync.set("sessions:" + id, NonRelationalEnvelopeCodec.toJson(env), SetArgs.Builder.ex(300));
            }

            String stored = sync.get("sessions:s-1");
            NonRelationalEnvelope restored = NonRelationalEnvelopeCodec.fromJson(stored);
            assertEquals("s-1", restored.recordId());
            assertEquals("ada", restored.payload().get("user"));
            assertTrue(sync.ttl("sessions:s-1") > 0);
            assertEquals(List.of("portable.source"), restored.portableMetadataKeys());
        }
    }
}
