package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DynamoDbEdgeCaseTest {
    @Container
    private static final GenericContainer<?> DYNAMO = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_DYNAMODB_IMAGE", "amazon/dynamodb-local:2.5.3"))
        .withExposedPorts(8000);

    private DynamoDbConnector connector;

    @BeforeAll
    void seedTable() {
        System.setProperty("aws.accessKeyId", "local");
        System.setProperty("aws.secretAccessKey", "local");
        connector = new DynamoDbConnector();
        try (DynamoDbClient client = localClient()) {
            client.createTable(CreateTableRequest.builder()
                .tableName("edge_composite")
                .billingMode(BillingMode.PAY_PER_REQUEST)
                .attributeDefinitions(
                    AttributeDefinition.builder()
                        .attributeName("pk").attributeType(ScalarAttributeType.S).build(),
                    AttributeDefinition.builder()
                        .attributeName("sk").attributeType(ScalarAttributeType.N).build())
                .keySchema(
                    KeySchemaElement.builder().attributeName("pk").keyType(KeyType.HASH).build(),
                    KeySchemaElement.builder().attributeName("sk").keyType(KeyType.RANGE).build())
                .build());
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

    private ConnectorConfig config(Map<String, String> extra) {
        Map<String, String> options = new LinkedHashMap<>();
        options.put("region", "us-east-1");
        options.put("endpointOverride",
            "http://" + DYNAMO.getHost() + ":" + DYNAMO.getMappedPort(8000));
        options.put("table", "edge_composite");
        options.putAll(extra);
        return new ConnectorConfig("dynamodb", options, null, Duration.ofSeconds(5));
    }

    @Test
    void discoversCompositeKeySchemaAndAttributeTypes() {
        DynamoDbDiscovery discovery = connector.discover(config(Map.of()));
        assertEquals(2, discovery.activeTable().keySchema().size());
        assertEquals("HASH", discovery.activeTable().keySchema().get(0).keyType());
        assertEquals("RANGE", discovery.activeTable().keySchema().get(1).keyType());
        assertEquals("N", discovery.activeTable().attributeTypes().get("sk"));
    }

    @Test
    void roundTripsRichAttributeTypesAcrossPagedConsistentScans() {
        byte[] bin = new byte[] {0, 42, (byte) 255};
        DynamoDbItem rich = new DynamoDbItem(Map.of(
            "pk", AttributeValue.fromS("p1"),
            "sk", AttributeValue.fromN("1"),
            "bin", AttributeValue.fromB(SdkBytes.fromByteArray(bin)),
            "tags", AttributeValue.fromSs(List.of("a", "b")),
            "nums", AttributeValue.fromNs(List.of("10", "20")),
            "nested", AttributeValue.fromM(Map.of(
                "list", AttributeValue.fromL(List.of(
                    AttributeValue.fromS("x"), AttributeValue.fromBool(true)))))));
        DynamoDbItem second = new DynamoDbItem(Map.of(
            "pk", AttributeValue.fromS("p2"),
            "sk", AttributeValue.fromN("2"),
            "note", AttributeValue.fromS("second")));
        try (DynamoDbWriter writer = connector.openWriter(config(Map.of()), "edge_composite")) {
            writer.write(List.of(rich, second), new ConnectorLifecycle.BatchLimit(10, 4096));
        }
        List<DynamoDbItem> readBack = new ArrayList<>();
        try (DynamoDbReader reader = connector.openReader(
            config(Map.of("pageSize", "1", "consistentRead", "true")), "edge_composite")) {
            while (true) {
                List<DynamoDbItem> page = reader.readBatch(
                    new ConnectorLifecycle.BatchLimit(1, 4096));
                if (page.isEmpty()) break;
                readBack.addAll(page);
            }
        }
        assertEquals(2, readBack.size());
        DynamoDbItem found = readBack.stream()
            .filter(item -> "p1".equals(item.attributes().get("pk").s()))
            .findFirst().orElseThrow();
        assertArrayEquals(bin, found.attributes().get("bin").b().asByteArray());
        assertEquals(List.of("a", "b"), found.attributes().get("tags").ss());
        assertTrue(found.attributes().get("nested").m().get("list").l().get(1).bool());
    }

    @Test
    void rejectsClosedHandlesAndMissingTableAccess() {
        try (DynamoDbReader missing = connector.openReader(config(Map.of()), "missing_edge")) {
            assertThrows(ConnectorException.class,
                () -> missing.readBatch(new ConnectorLifecycle.BatchLimit(1, 256)));
        }
        DynamoDbReader closedReader = connector.openReader(config(Map.of()), "edge_composite");
        closedReader.close();
        assertEquals("DYNAMODB_READER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedReader.readBatch(new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
        DynamoDbWriter closedWriter = connector.openWriter(config(Map.of()), "edge_composite");
        closedWriter.close();
        assertEquals("DYNAMODB_WRITER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedWriter.write(List.of(),
                    new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
    }
}
