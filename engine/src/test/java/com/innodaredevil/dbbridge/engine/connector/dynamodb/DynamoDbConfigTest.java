package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

class DynamoDbConfigTest {
    @Test
    void parsesDefaultsAndLoopbackLocalEndpoint() {
        ConnectorConfig config = new ConnectorConfig(
            "dynamodb",
            Map.of("region", "us-east-1",
                "endpointOverride", "http://127.0.0.1:8000",
                "table", "orders_table"),
            null,
            Duration.ofSeconds(5));
        DynamoDbConfig.Settings settings = DynamoDbConfig.parse(config);

        assertEquals(Region.US_EAST_1, settings.region());
        assertEquals("http://127.0.0.1:8000", settings.endpointOverride().toString());
        assertEquals("orders_table", settings.table());
        assertEquals(100, settings.pageSize());
    }

    @Test
    void rejectsStaticSecretsAndInsecureRemoteHttpEndpoint() {
        assertThrows(ConnectorException.class, () -> DynamoDbConfig.parse(
            new ConnectorConfig("dynamodb", Map.of("region", "us-east-1"),
                new ConnectorConfig.SecretReference("static-key"),
                Duration.ofSeconds(5))));
        assertThrows(ConnectorException.class, () -> DynamoDbConfig.parse(
            new ConnectorConfig("dynamodb",
                Map.of("region", "us-east-1",
                    "endpointOverride", "http://dynamodb.example.com"),
                null, Duration.ofSeconds(5))));
        assertThrows(IllegalArgumentException.class, () -> new ConnectorConfig("dynamodb",
            Map.of("region", "us-east-1",
                "endpointOverride", "https://user:pass@localhost:8000"),
            null, Duration.ofSeconds(5)));
        assertThrows(ConnectorException.class,
            () -> DynamoDbConfig.parseEndpoint("https://user:pass@localhost:8000"));
    }

    @Test
    void rejectsInvalidRegionTableAndPageSize() {
        assertThrows(ConnectorException.class, () -> DynamoDbConfig.parse(
            new ConnectorConfig("dynamodb", Map.of("region", "invalid"),
                null, Duration.ofSeconds(5))));
        assertThrows(ConnectorException.class, () -> DynamoDbConfig.parse(
            new ConnectorConfig("dynamodb",
                Map.of("region", "us-west-2", "table", "ab"),
                null, Duration.ofSeconds(5))));
        assertThrows(ConnectorException.class, () -> DynamoDbConfig.parse(
            new ConnectorConfig("dynamodb",
                Map.of("region", "us-west-2", "pageSize", "5000"),
                null, Duration.ofSeconds(5))));
    }

    @Test
    void convertsNestedMapsListsSetsAndBinaryAttributes() {
        DynamoDbItem item = new DynamoDbItem(Map.of(
            "pk", AttributeValue.fromS("order#1"),
            "amount", AttributeValue.fromN("99.50"),
            "payload", AttributeValue.fromB(SdkBytes.fromByteArray(new byte[] {1, 2, 3})),
            "tags", AttributeValue.fromSs(List.of("a", "b")),
            "meta", AttributeValue.fromM(Map.of(
                "ok", AttributeValue.fromBool(true),
                "items", AttributeValue.fromL(List.of(AttributeValue.fromN("1")))))));
        assertTrue(item.serializedSize() > 20);
        Map<String, Object> plain = item.toPlainMap();
        assertEquals("order#1", plain.get("pk"));
        assertEquals("99.50", plain.get("amount"));
    }

    @Test
    void translatesThrottlingAndNotFoundErrors() {
        assertEquals(ConnectorException.ErrorCategory.CONNECTION,
            DynamoDbErrors.translate(
                software.amazon.awssdk.services.dynamodb.model.ProvisionedThroughputExceededException
                    .builder().message("throttled").build(), "scan").category());
        assertEquals(ConnectorException.ErrorCategory.DATA,
            DynamoDbErrors.translate(
                software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException
                    .builder().message("missing").build(), "scan").category());
    }
}
