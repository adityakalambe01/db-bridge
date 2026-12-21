package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DynamoDbProviderContractTest
    extends ConnectorProviderContractTest<DynamoDbDiscovery, DynamoDbItem> {
    @Container
    private static final GenericContainer<?> DYNAMO = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_DYNAMODB_IMAGE", "amazon/dynamodb-local:2.5.3"))
        .withExposedPorts(8000);

    private DynamoDbConnector connector;
    private DynamoDbReader reader;
    private DynamoDbWriter writer;

    @BeforeAll
    void seedTable() {
        System.setProperty("aws.accessKeyId", "local");
        System.setProperty("aws.secretAccessKey", "local");
        connector = new DynamoDbConnector();
        try (DynamoDbClient client = localClient()) {
            client.createTable(CreateTableRequest.builder()
                .tableName("contract_items")
                .billingMode(BillingMode.PAY_PER_REQUEST)
                .attributeDefinitions(AttributeDefinition.builder()
                    .attributeName("id").attributeType(ScalarAttributeType.S).build())
                .keySchema(KeySchemaElement.builder()
                    .attributeName("id").keyType(KeyType.HASH).build())
                .build());
            client.putItem(PutItemRequest.builder().tableName("contract_items")
                .item(Map.of("id", AttributeValue.fromS("1"),
                    "name", AttributeValue.fromS("alpha"))).build());
            client.putItem(PutItemRequest.builder().tableName("contract_items")
                .item(Map.of("id", AttributeValue.fromS("2"),
                    "name", AttributeValue.fromS("beta"))).build());
        }
    }

    private DynamoDbClient localClient() {
        return DynamoDbClient.builder()
            .region(Region.US_EAST_1)
            .endpointOverride(URI.create("http://" + DYNAMO.getHost() + ":" + DYNAMO.getMappedPort(8000)))
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create("local", "local")))
            .build();
    }

    @Override protected Connector connector() { return connector; }
    @Override protected boolean orderedReads() { return false; }

    @Override
    protected ConnectorConfig validConfig() {
        return new ConnectorConfig("dynamodb",
            Map.of("region", "us-east-1",
                "endpointOverride", "http://" + DYNAMO.getHost() + ":" + DYNAMO.getMappedPort(8000),
                "table", "contract_items"),
            null, Duration.ofSeconds(5));
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return new ConnectorConfig("dynamodb",
            Map.of("region", "us-east-1",
                "endpointOverride", "http://127.0.0.1:1"),
            null, Duration.ofSeconds(2));
    }

    @Override
    protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(2, 256);
    }

    @Override protected void testConnection(ConnectorConfig config) { connector.testConnection(config); }
    @Override protected DynamoDbDiscovery discover(ConnectorConfig config) { return connector.discover(config); }

    @Override
    protected DynamoDbReader openReader(ConnectorConfig config) {
        return reader = connector.openReader(config, "contract_items");
    }

    @Override
    protected DynamoDbReader openFailingReader(ConnectorConfig config) {
        return reader = connector.openReader(config, "missing_table");
    }

    @Override
    protected DynamoDbReader openOversizedRecordReader(ConnectorConfig config) {
        return openReader(config);
    }

    @Override
    protected DynamoDbWriter openWriter(ConnectorConfig config) {
        return writer = connector.openWriter(config, "contract_items");
    }

    @Override
    protected DynamoDbWriter openFailingWriter(ConnectorConfig config) {
        return writer = connector.openWriter(config, "missing_table");
    }

    @Override
    protected List<DynamoDbItem> sampleWriteBatch() {
        return List.of(new DynamoDbItem(Map.of(
            "id", AttributeValue.fromS("100"),
            "name", AttributeValue.fromS("gamma"))));
    }

    @Override
    protected List<DynamoDbItem> expectedReadRecords() {
        return List.of(
            new DynamoDbItem(Map.of("id", AttributeValue.fromS("1"),
                "name", AttributeValue.fromS("alpha"))),
            new DynamoDbItem(Map.of("id", AttributeValue.fromS("2"),
                "name", AttributeValue.fromS("beta"))));
    }

    @Override
    protected List<DynamoDbItem> oversizedWriteBatch(ConnectorLifecycle.BatchLimit limit) {
        return List.of(new DynamoDbItem(Map.of(
            "id", AttributeValue.fromS("big"),
            "name", AttributeValue.fromS("x".repeat(limit.maxBytes() + 1)))));
    }

    @Override protected ToIntFunction<DynamoDbItem> serializedSize() { return DynamoDbItem::serializedSize; }

    @Override
    protected void assertWrittenBatch(List<DynamoDbItem> expected) {
        try (DynamoDbClient client = localClient()) {
            var item = client.getItem(GetItemRequest.builder().tableName("contract_items")
                .key(Map.of("id", AttributeValue.fromS("100"))).build()).item();
            assertEquals("gamma", item.get("name").s());
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        try (DynamoDbClient client = localClient()) {
            var item = client.getItem(GetItemRequest.builder().tableName("contract_items")
                .key(Map.of("id", AttributeValue.fromS("big"))).build()).item();
            assertTrue(item == null || item.isEmpty());
        }
    }

    @Override protected void assertReaderReleased() { assertTrue(reader == null || reader.isClosed()); }
    @Override protected void assertWriterReleased() { assertTrue(writer == null || writer.isClosed()); }
    @Override protected void invokeFailureScenario() { connector.testConnection(invalidConfig()); }
}
