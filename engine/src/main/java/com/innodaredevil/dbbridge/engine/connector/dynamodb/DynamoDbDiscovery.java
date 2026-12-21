package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import java.util.List;
import java.util.Map;

public record DynamoDbDiscovery(
    String region,
    List<String> tables,
    DynamoDbTable activeTable,
    List<String> limitations
) {
    public DynamoDbDiscovery {
        tables = List.copyOf(tables);
        limitations = List.copyOf(limitations);
    }

    public record DynamoDbTable(
        String name,
        List<KeyElement> keySchema,
        Map<String, String> attributeTypes,
        List<String> secondaryIndexes,
        String billingMode,
        long itemCount
    ) {
        public DynamoDbTable {
            keySchema = List.copyOf(keySchema);
            attributeTypes = Map.copyOf(attributeTypes);
            secondaryIndexes = List.copyOf(secondaryIndexes);
        }
    }

    public record KeyElement(String attributeName, String keyType) {}
}
