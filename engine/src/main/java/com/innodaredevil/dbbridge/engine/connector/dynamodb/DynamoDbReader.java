package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;

public final class DynamoDbReader
    implements ConnectorLifecycle.BoundedReader<DynamoDbItem> {
    private final DynamoDbClient client;
    private final DynamoDbConfig.Settings settings;
    private final String table;
    private final Deque<DynamoDbItem> buffer = new ArrayDeque<>();
    private Map<String, AttributeValue> lastEvaluatedKey;
    private boolean exhausted;
    private DynamoDbItem pendingItem;
    private boolean closed;

    DynamoDbReader(ConnectorConfig config, String table) {
        this.settings = DynamoDbConfig.parse(config);
        String target = table == null || table.isBlank() ? settings.table() : table.trim();
        if (target == null || target.isBlank()) {
            throw DynamoDbConfig.configuration("DynamoDB table is required for reads");
        }
        if (!DynamoDbConfig.isValidTableName(target)) {
            throw DynamoDbConfig.configuration("DynamoDB table name is invalid");
        }
        this.table = target;
        this.client = DynamoDbConfig.createClient(settings);
    }

    @Override
    public List<DynamoDbItem> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) {
            throw DynamoDbErrors.dataError("DYNAMODB_READER_CLOSED",
                "DynamoDB reader is closed");
        }
        if (limit == null) {
            throw DynamoDbErrors.dataError("DYNAMODB_NULL_BATCH_LIMIT",
                "Batch limit is required");
        }
        List<DynamoDbItem> batch = new ArrayList<>();
        int totalBytes = 0;
        try {
            while (batch.size() < limit.maxRecords()) {
                DynamoDbItem item = pendingItem;
                if (item != null) {
                    pendingItem = null;
                } else {
                    item = nextItem();
                    if (item == null) break;
                }
                int size = item.serializedSize();
                if (size > limit.maxBytes()) {
                    throw DynamoDbErrors.dataError("DYNAMODB_RECORD_TOO_LARGE",
                        "DynamoDB item exceeds batch byte limit");
                }
                if (size > limit.maxBytes() - totalBytes) {
                    pendingItem = item;
                    break;
                }
                totalBytes = Math.addExact(totalBytes, size);
                batch.add(item);
            }
            return List.copyOf(batch);
        } catch (ConnectorException error) {
            throw error;
        } catch (ArithmeticException error) {
            throw DynamoDbErrors.dataError("DYNAMODB_BATCH_TOO_LARGE",
                "Batch byte size overflowed");
        } catch (RuntimeException error) {
            close();
            throw DynamoDbErrors.translate(error, "bounded scan");
        }
    }

    private DynamoDbItem nextItem() {
        while (buffer.isEmpty()) {
            if (exhausted) return null;
            ScanRequest.Builder request = ScanRequest.builder()
                .tableName(table)
                .limit(settings.pageSize())
                .consistentRead(settings.consistentRead());
            if (lastEvaluatedKey != null && !lastEvaluatedKey.isEmpty()) {
                request.exclusiveStartKey(lastEvaluatedKey);
            }
            ScanResponse response = client.scan(request.build());
            for (Map<String, AttributeValue> item : response.items()) {
                buffer.addLast(new DynamoDbItem(item));
            }
            if (response.hasLastEvaluatedKey() && !response.lastEvaluatedKey().isEmpty()) {
                lastEvaluatedKey = response.lastEvaluatedKey();
            } else {
                lastEvaluatedKey = null;
                exhausted = true;
            }
        }
        return buffer.pollFirst();
    }

    public Map<String, AttributeValue> lastEvaluatedKey() {
        return lastEvaluatedKey == null ? Map.of() : Map.copyOf(lastEvaluatedKey);
    }

    @Override
    public void cancel() {
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        buffer.clear();
        pendingItem = null;
        client.close();
    }

    public boolean isClosed() {
        return closed;
    }
}
