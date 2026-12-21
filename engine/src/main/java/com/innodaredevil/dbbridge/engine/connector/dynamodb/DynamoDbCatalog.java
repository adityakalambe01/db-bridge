package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndexDescription;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.ListTablesRequest;
import software.amazon.awssdk.services.dynamodb.model.ListTablesResponse;
import software.amazon.awssdk.services.dynamodb.model.LocalSecondaryIndexDescription;
import software.amazon.awssdk.services.dynamodb.model.TableDescription;

final class DynamoDbCatalog {
    static final List<String> LIMITATIONS = List.of(
        "Static AWS access keys are never accepted in connector config; standard AWS credential provider chain is required.",
        "Plaintext HTTP endpointOverride is restricted to loopback hosts (DynamoDB Local).",
        "BatchWriteItem is bounded to DynamoDB's 25-item request limit; batches exceeding 25 items are written in sequential chunks (partial commit possible on later chunk failure) and unprocessed items fail explicitly.",
        "Relational DDL, multi-item ACID transactions, and durable checkpoints are not advertised.");

    private DynamoDbCatalog() {}

    static void testConnection(ConnectorConfig config) {
        DynamoDbConfig.Settings settings = DynamoDbConfig.parse(config);
        try (DynamoDbClient client = DynamoDbConfig.createClient(settings)) {
            if (settings.table() != null) {
                client.describeTable(DescribeTableRequest.builder()
                    .tableName(settings.table()).build());
            } else {
                client.listTables(ListTablesRequest.builder().limit(1).build());
            }
        } catch (RuntimeException error) {
            throw DynamoDbErrors.translate(error, "connection test");
        }
    }

    static DynamoDbDiscovery discover(ConnectorConfig config) {
        DynamoDbConfig.Settings settings = DynamoDbConfig.parse(config);
        try (DynamoDbClient client = DynamoDbConfig.createClient(settings)) {
            List<String> tables = new ArrayList<>();
            String lastTable = null;
            do {
                ListTablesRequest.Builder request = ListTablesRequest.builder().limit(100);
                if (lastTable != null) request.exclusiveStartTableName(lastTable);
                ListTablesResponse response = client.listTables(request.build());
                tables.addAll(response.tableNames());
                lastTable = response.lastEvaluatedTableName();
            } while (lastTable != null);
            DynamoDbDiscovery.DynamoDbTable activeTable = settings.table() == null
                ? null : describe(client, settings.table());
            return new DynamoDbDiscovery(
                settings.region().id(), tables, activeTable, LIMITATIONS);
        } catch (RuntimeException error) {
            throw DynamoDbErrors.translate(error, "discovery");
        }
    }

    private static DynamoDbDiscovery.DynamoDbTable describe(
        DynamoDbClient client, String tableName
    ) {
        TableDescription desc = client.describeTable(
            DescribeTableRequest.builder().tableName(tableName).build()).table();
        List<DynamoDbDiscovery.KeyElement> keys = new ArrayList<>();
        for (KeySchemaElement element : desc.keySchema()) {
            keys.add(new DynamoDbDiscovery.KeyElement(
                element.attributeName(), element.keyTypeAsString()));
        }
        Map<String, String> attrs = new LinkedHashMap<>();
        for (AttributeDefinition def : desc.attributeDefinitions()) {
            attrs.put(def.attributeName(), def.attributeTypeAsString());
        }
        List<String> indexes = new ArrayList<>();
        for (GlobalSecondaryIndexDescription gsi : desc.globalSecondaryIndexes()) {
            indexes.add("GSI:" + gsi.indexName());
        }
        for (LocalSecondaryIndexDescription lsi : desc.localSecondaryIndexes()) {
            indexes.add("LSI:" + lsi.indexName());
        }
        String billing = desc.billingModeSummary() == null
            ? "PROVISIONED" : desc.billingModeSummary().billingModeAsString();
        long itemCount = desc.itemCount() == null ? 0L : desc.itemCount();
        return new DynamoDbDiscovery.DynamoDbTable(
            tableName, keys, attrs, indexes, billing, itemCount);
    }
}
