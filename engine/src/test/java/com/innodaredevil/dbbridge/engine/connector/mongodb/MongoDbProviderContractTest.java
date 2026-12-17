package com.innodaredevil.dbbridge.engine.connector.mongodb;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.bson.Document;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MongoDbProviderContractTest
    extends ConnectorProviderContractTest<MongoDbDiscovery, Map<String, Object>> {
    @Container
    private static final MongoDBContainer MONGO =
        new MongoDBContainer(MongoDbTestContainerImage.configured());

    private MongoDbConnector connector;
    private MongoDbReader reader;
    private MongoDbWriter writer;

    @BeforeAll
    void setUpDatabase() {
        connector = new MongoDbConnector();
        try (MongoClient client = MongoClients.create(
            "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017))) {
            for (int id = 1; id <= 3; id++) {
                client.getDatabase("dbbridge").getCollection("contract_read")
                    .insertOne(new Document("_id", id).append("name", "name-" + id));
            }
        }
    }

    @Override
    protected Connector connector() {
        return connector;
    }

    @Override
    protected ConnectorConfig validConfig() {
        return config(MONGO.getHost(), MONGO.getMappedPort(27017));
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return config("127.0.0.1", 1);
    }

    private ConnectorConfig config(String host, int port) {
        return new ConnectorConfig(
            "mongodb",
            Map.of("host", host, "port", Integer.toString(port),
                "database", "dbbridge", "fieldScanMode", "FULL"),
            null, Duration.ofSeconds(5));
    }

    @Override
    protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(2, 256);
    }

    @Override
    protected void testConnection(ConnectorConfig config) {
        connector.testConnection(config);
    }

    @Override
    protected MongoDbDiscovery discover(ConnectorConfig config) {
        return connector.discover(config);
    }

    @Override
    protected MongoDbReader openReader(ConnectorConfig config) {
        reader = connector.openReader(config, "dbbridge", "contract_read");
        return reader;
    }

    @Override
    protected MongoDbReader openFailingReader(ConnectorConfig config) {
        reader = connector.openReader(config, "dbbridge", "missing_collection");
        return reader;
    }

    @Override
    protected MongoDbReader openOversizedRecordReader(ConnectorConfig config) {
        return openReader(config);
    }

    @Override
    protected MongoDbWriter openWriter(ConnectorConfig config) {
        writer = connector.openWriter(config, "dbbridge", "contract_write");
        return writer;
    }

    @Override
    protected MongoDbWriter openFailingWriter(ConnectorConfig config) {
        writer = connector.openWriter(config, "dbbridge", "contract_write\u0000");
        return writer;
    }

    @Override
    protected List<Map<String, Object>> sampleWriteBatch() {
        return List.of(new Document("_id", 100).append("value", "München 😀"));
    }

    @Override
    protected List<Map<String, Object>> expectedReadRecords() {
        return List.of(row(1, "name-1"), row(2, "name-2"), row(3, "name-3"));
    }

    @Override
    protected List<Map<String, Object>> oversizedWriteBatch(
        ConnectorLifecycle.BatchLimit limit
    ) {
        return List.of(new Document("_id", 200)
            .append("value", "x".repeat(limit.maxBytes() + 1)));
    }

    @Override
    protected ToIntFunction<Map<String, Object>> serializedSize() {
        return MongoDbReader::serializedSize;
    }

    @Override
    protected void assertWrittenBatch(List<Map<String, Object>> expected) {
        try (MongoClient client = MongoClients.create(
            "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017))) {
            Document actual = client.getDatabase("dbbridge")
                .getCollection("contract_write").find(new Document("_id", 100)).first();
            assertEquals("München 😀", actual.getString("value"));
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        try (MongoClient client = MongoClients.create(
            "mongodb://" + MONGO.getHost() + ":" + MONGO.getMappedPort(27017))) {
            assertEquals(0, client.getDatabase("dbbridge")
                .getCollection("contract_write").countDocuments(new Document("_id", 200)));
        }
    }

    @Override
    protected void assertReaderReleased() {
        if (reader != null && !reader.isClosed()) {
            throw new AssertionError("MongoDB reader resources remain open");
        }
    }

    @Override
    protected void assertWriterReleased() {
        if (writer != null && !writer.isClosed()) {
            throw new AssertionError("MongoDB writer resources remain open");
        }
    }

    @Override
    protected void invokeFailureScenario() {
        connector.testConnection(invalidConfig());
    }

    private static Document row(int id, String name) {
        return new Document("_id", id).append("name", name);
    }
}
