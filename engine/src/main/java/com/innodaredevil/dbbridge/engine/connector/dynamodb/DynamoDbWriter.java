package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.BatchWriteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.BatchWriteItemResponse;
import software.amazon.awssdk.services.dynamodb.model.DescribeTableRequest;
import software.amazon.awssdk.services.dynamodb.model.PutRequest;
import software.amazon.awssdk.services.dynamodb.model.WriteRequest;

public final class DynamoDbWriter
    implements ConnectorLifecycle.BoundedWriter<DynamoDbItem> {
    private static final int MAX_BATCH_WRITE_ITEMS = 25;

    private final DynamoDbClient client;
    private final String table;
    private boolean closed;

    DynamoDbWriter(ConnectorConfig config, String table) {
        DynamoDbConfig.Settings settings = DynamoDbConfig.parse(config);
        String target = table == null || table.isBlank() ? settings.table() : table.trim();
        if (target == null || target.isBlank()) {
            throw DynamoDbConfig.configuration("DynamoDB table is required for writes");
        }
        if (!DynamoDbConfig.isValidTableName(target)) {
            throw DynamoDbConfig.configuration("DynamoDB table name is invalid");
        }
        this.table = target;
        this.client = DynamoDbConfig.createClient(settings);
    }

    @Override
    public void write(List<DynamoDbItem> records, ConnectorLifecycle.BatchLimit limit) {
        if (closed) {
            throw DynamoDbErrors.dataError("DYNAMODB_WRITER_CLOSED",
                "DynamoDB writer is closed");
        }
        if (records == null) {
            throw DynamoDbErrors.dataError("DYNAMODB_NULL_BATCH", "Batch is required");
        }
        if (limit == null) {
            throw DynamoDbErrors.dataError("DYNAMODB_NULL_BATCH_LIMIT",
                "Batch limit is required");
        }
        if (records.isEmpty()) return;
        validateBatch(records, limit);
        try {
            for (int start = 0; start < records.size(); start += MAX_BATCH_WRITE_ITEMS) {
                int end = Math.min(start + MAX_BATCH_WRITE_ITEMS, records.size());
                List<WriteRequest> requests = new ArrayList<>(end - start);
                for (int i = start; i < end; i++) {
                    requests.add(WriteRequest.builder()
                        .putRequest(PutRequest.builder()
                            .item(records.get(i).attributes())
                            .build())
                        .build());
                }
                BatchWriteItemResponse response = client.batchWriteItem(
                    BatchWriteItemRequest.builder()
                        .requestItems(Map.of(table, requests))
                        .build());
                if (response.hasUnprocessedItems()
                    && !response.unprocessedItems().isEmpty()) {
                    int remaining = response.unprocessedItems().values().stream()
                        .mapToInt(List::size).sum();
                    if (remaining > 0) {
                        throw new ConnectorException(
                            ConnectorException.ErrorCategory.CONNECTION,
                            "DYNAMODB_UNPROCESSED_ITEMS", true,
                            "DynamoDB left " + remaining + " unprocessed item(s) in batch write");
                    }
                }
            }
        } catch (RuntimeException error) {
            throw DynamoDbErrors.translate(error, "batch write");
        }
    }

    private void validateBatch(
        List<DynamoDbItem> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (records.size() > limit.maxRecords()) {
            throw DynamoDbErrors.dataError("DYNAMODB_BATCH_TOO_LARGE",
                "DynamoDB batch exceeds maximum record count");
        }
        int totalBytes = 0;
        for (DynamoDbItem item : records) {
            if (item == null) {
                throw DynamoDbErrors.dataError("DYNAMODB_NULL_RECORD",
                    "DynamoDB item must not be null");
            }
            int size = item.serializedSize();
            if (size > limit.maxBytes()) {
                throw DynamoDbErrors.dataError("DYNAMODB_RECORD_TOO_LARGE",
                    "DynamoDB item exceeds batch byte limit");
            }
            try {
                totalBytes = Math.addExact(totalBytes, size);
            } catch (ArithmeticException error) {
                throw DynamoDbErrors.dataError("DYNAMODB_BATCH_TOO_LARGE",
                    "DynamoDB batch byte size overflowed");
            }
            if (totalBytes > limit.maxBytes()) {
                throw DynamoDbErrors.dataError("DYNAMODB_BATCH_TOO_LARGE",
                    "DynamoDB batch exceeds maximum byte limit");
            }
        }
    }

    @Override
    public void flush() {
        if (closed) {
            throw DynamoDbErrors.dataError("DYNAMODB_WRITER_CLOSED",
                "DynamoDB writer is closed");
        }
        try {
            client.describeTable(DescribeTableRequest.builder().tableName(table).build());
        } catch (RuntimeException error) {
            throw DynamoDbErrors.translate(error, "flush");
        }
    }

    @Override
    public void cancel() {
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        client.close();
    }

    public boolean isClosed() {
        return closed;
    }
}
