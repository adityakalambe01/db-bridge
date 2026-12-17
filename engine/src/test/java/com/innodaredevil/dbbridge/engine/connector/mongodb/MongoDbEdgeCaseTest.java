package com.innodaredevil.dbbridge.engine.connector.mongodb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MongoDbEdgeCaseTest {
    @Container
    private static final MongoDBContainer MONGO =
        new MongoDBContainer(MongoDbTestContainerImage.configured());

    private MongoDbConnector connector;
    private ConnectorConfig config;

    @BeforeAll
    void setUp() {
        connector = new MongoDbConnector();
        config = new ConnectorConfig(
            "mongodb",
            Map.of("host", MONGO.getHost(),
                "port", Integer.toString(MONGO.getMappedPort(27017)),
                "database", "dbbridge", "fieldScanMode", "FULL"),
            null, Duration.ofSeconds(5));
    }

    @Test
    void preservesHeterogeneousBsonNullMissingAndNestedValues() {
        try (MongoClient client = MongoClients.create(MONGO.getConnectionString())) {
            var collection = client.getDatabase("dbbridge").getCollection("bson_contract");
            ObjectId objectId = new ObjectId();
            collection.insertOne(new Document("_id", 1)
                .append("objectId", objectId)
                .append("decimal", new Decimal128(new BigDecimal("12345.6789")))
                .append("binary", new Binary("payload".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .append("nested", new Document("array",
                    new ArrayList<Object>(Arrays.asList("a", 2, null))))
                .append("explicitNull", null));
            collection.insertOne(new Document("_id", 2).append("onlyInSecond", true));

            Document first = collection.find(new Document("_id", 1)).first();
            Document second = collection.find(new Document("_id", 2)).first();
            assertEquals(objectId, first.getObjectId("objectId"));
            assertEquals(new Decimal128(new BigDecimal("12345.6789")), first.get("decimal"));
            assertEquals("payload", new String(
                first.get("binary", Binary.class).getData(),
                java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(Arrays.asList("a", 2, null),
                first.get("nested", Document.class).getList("array", Object.class));
            assertTrue(first.containsKey("explicitNull"));
            assertNull(first.get("explicitNull"));
            assertTrue(!second.containsKey("explicitNull"));
        }
        var profile = connector.profileCollection(config, "dbbridge", "bson_contract");
        assertEquals("top-level BSON fields only", profile.profiling().get("fieldScope"));
        var nullProfile = profile.fields().stream()
            .filter(field -> "explicitNull".equals(field.name()))
            .findFirst().orElseThrow();
        assertEquals(1, nullProfile.presentCount());
        assertEquals(1, nullProfile.nullCount());
        assertEquals(1, nullProfile.missingCount());
    }

    @Test
    void discoversViewsWithoutTreatingThemAsIndexedCollections() {
        try (MongoClient client = MongoClients.create(MONGO.getConnectionString())) {
            client.getDatabase("dbbridge").createView(
                "bson_contract_view", "bson_contract", List.of());
        }
        var view = connector.discover(config).collections().stream()
            .filter(collection -> "bson_contract_view".equals(collection.name()))
            .findFirst().orElseThrow();
        assertEquals("view", view.type());
        assertTrue(view.indexes().isEmpty());
    }

    @Test
    void reportsPartialBulkFailureAndKeepsSuccessfulUnorderedWrites() {
        try (MongoClient client = MongoClients.create(MONGO.getConnectionString())) {
            client.getDatabase("dbbridge").getCollection("contract_write")
                .insertOne(new Document("_id", 300));
        }
        try (MongoDbWriter writer =
                 connector.openWriter(config, "dbbridge", "contract_write")) {
            List<Map<String, Object>> records = List.of(
                new Document("_id", 300).append("duplicate", true),
                new Document("_id", 301).append("duplicate", false));
            ConnectorException failure = assertThrows(
                ConnectorException.class,
                () -> writer.write(records, new ConnectorLifecycle.BatchLimit(2, 4096)));
            assertEquals("MONGODB_BULK_WRITE_ERROR", failure.vendorCode());
            assertTrue(failure.getMessage().contains("index=0"));
        }
        try (MongoClient client = MongoClients.create(MONGO.getConnectionString())) {
            assertEquals(1, client.getDatabase("dbbridge").getCollection("contract_write")
                .countDocuments(new Document("_id", 300)));
            assertEquals(1, client.getDatabase("dbbridge").getCollection("contract_write")
                .countDocuments(new Document("_id", 301)));
        }
    }

    @Test
    void readsAndWritesLargeButValidBsonDocumentWithinExplicitBudget() {
        String payload = "x".repeat(15 * 1024 * 1024);
        var record = new Document("_id", "large").append("payload", payload);
        int bsonBytes = MongoDbReader.serializedSize(record);
        assertTrue(bsonBytes < 16 * 1024 * 1024);
        ConnectorLifecycle.BatchLimit limit =
            new ConnectorLifecycle.BatchLimit(1, 17 * 1024 * 1024);
        try (MongoDbWriter writer =
                 connector.openWriter(config, "dbbridge", "large_documents")) {
            writer.write(List.of(record), limit);
        }
        try (MongoDbReader reader =
                 connector.openReader(config, "dbbridge", "large_documents")) {
            List<Map<String, Object>> batch = reader.readBatch(limit);
            assertEquals(1, batch.size());
            assertEquals(payload.length(), ((String) batch.getFirst().get("payload")).length());
            assertTrue(reader.readBatch(limit).isEmpty());
        }
        var oversized = new Document("_id", "over-limit")
            .append("payload", "x".repeat(16 * 1024 * 1024));
        try (MongoDbWriter writer =
                 connector.openWriter(config, "dbbridge", "large_documents")) {
            ConnectorException failure = assertThrows(
                ConnectorException.class, () -> writer.write(List.of(oversized), limit));
            assertEquals("MONGODB_DOCUMENT_TOO_LARGE", failure.vendorCode());
        }
    }
}
