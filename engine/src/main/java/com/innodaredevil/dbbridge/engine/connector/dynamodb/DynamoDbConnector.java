package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.DocumentConnector;
import java.util.List;
import java.util.Set;

public final class DynamoDbConnector implements DocumentConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, false, true, false, true);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "dynamodb", "Amazon DynamoDB", ConnectorFamily.DOCUMENT,
            "AWS SDK for Java DynamoDB", "2.54.19", "1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "region", "AWS Region", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "endpointOverride", "Endpoint override (DynamoDB Local)",
                    ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "table", "Table name", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "pageSize", "Scan page size", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "consistentRead", "Strongly consistent read",
                    ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField(
                    "maxRetries", "Maximum retry attempts",
                    ConnectorConfig.FieldKind.INTEGER, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(
            ConnectorCapability.CONNECTION_TEST,
            ConnectorCapability.DISCOVERY,
            ConnectorCapability.BOUNDED_READ,
            ConnectorCapability.BOUNDED_WRITE,
            ConnectorCapability.BULK_OPERATIONS,
            ConnectorCapability.VALIDATION);
    }

    public void testConnection(ConnectorConfig config) {
        DynamoDbCatalog.testConnection(config);
    }

    public DynamoDbDiscovery discover(ConnectorConfig config) {
        return DynamoDbCatalog.discover(config);
    }

    public DynamoDbReader openReader(ConnectorConfig config, String table) {
        return new DynamoDbReader(config, table);
    }

    public DynamoDbWriter openWriter(ConnectorConfig config, String table) {
        return new DynamoDbWriter(config, table);
    }
}
