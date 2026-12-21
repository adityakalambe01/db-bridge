package com.innodaredevil.dbbridge.engine.connector.couchbase;

import com.couchbase.client.java.json.JsonObject;
import com.couchbase.client.java.query.QueryOptions;
import com.couchbase.client.java.query.QueryResult;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class CouchbaseReader
    implements ConnectorLifecycle.BoundedReader<CouchbaseDocument> {
    private final CouchbaseConfig.Settings settings;
    private final CouchbaseConfig.ClusterSession session;
    private final Deque<CouchbaseDocument> buffer = new ArrayDeque<>();
    private long offset;
    private boolean exhausted;
    private CouchbaseDocument pendingDocument;
    private boolean closed;

    CouchbaseReader(ConnectorConfig config, Function<String, String> secretResolver) {
        this.settings = CouchbaseConfig.parse(config, secretResolver);
        this.session = CouchbaseConfig.openCluster(settings);
    }

    @Override
    public List<CouchbaseDocument> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) {
            throw CouchbaseErrors.dataError("COUCHBASE_READER_CLOSED",
                "Couchbase reader is closed");
        }
        if (limit == null) {
            throw CouchbaseErrors.dataError("COUCHBASE_NULL_BATCH_LIMIT",
                "Batch limit is required");
        }
        List<CouchbaseDocument> batch = new ArrayList<>();
        int totalBytes = 0;
        try {
            while (batch.size() < limit.maxRecords()) {
                CouchbaseDocument doc = pendingDocument;
                if (doc != null) {
                    pendingDocument = null;
                } else {
                    doc = nextDocument();
                    if (doc == null) break;
                }
                int size = doc.serializedSize();
                if (size > limit.maxBytes()) {
                    throw CouchbaseErrors.dataError("COUCHBASE_RECORD_TOO_LARGE",
                        "Couchbase document exceeds batch byte limit");
                }
                if (size > limit.maxBytes() - totalBytes) {
                    pendingDocument = doc;
                    break;
                }
                totalBytes = Math.addExact(totalBytes, size);
                batch.add(doc);
            }
            return List.copyOf(batch);
        } catch (ConnectorException error) {
            throw error;
        } catch (ArithmeticException error) {
            throw CouchbaseErrors.dataError("COUCHBASE_BATCH_TOO_LARGE",
                "Batch byte size overflowed");
        } catch (RuntimeException error) {
            close();
            throw CouchbaseErrors.translate(error, "bounded query read");
        }
    }

    private CouchbaseDocument nextDocument() {
        while (buffer.isEmpty()) {
            if (exhausted) return null;
            fetchNextPage();
        }
        return buffer.pollFirst();
    }

    private void fetchNextPage() {
        String target = CouchbaseConfig.quoteIdentifier(settings.bucket()) + "."
            + CouchbaseConfig.quoteIdentifier(settings.scope()) + "."
            + CouchbaseConfig.quoteIdentifier(settings.collection());
        String query = "SELECT META(d).id AS __id, META(d).cas AS __cas, d AS __doc FROM "
            + target + " AS d ORDER BY META(d).id LIMIT $limit OFFSET $offset";
        JsonObject params = JsonObject.create()
            .put("limit", settings.pageSize())
            .put("offset", offset);
        QueryResult result = session.cluster().query(
            query, QueryOptions.queryOptions().parameters(params).timeout(settings.timeout()));
        List<JsonObject> rows = result.rowsAsObject();
        for (JsonObject row : rows) {
            String id = row.getString("__id");
            Long cas = row.getLong("__cas");
            JsonObject docObj = row.getObject("__doc");
            Map<String, Object> body = docObj == null
                ? Map.of() : new LinkedHashMap<>(docObj.toMap());
            buffer.addLast(new CouchbaseDocument(id, cas == null ? 0L : cas, body));
        }
        offset += rows.size();
        if (rows.size() < settings.pageSize()) {
            exhausted = true;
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
        buffer.clear();
        pendingDocument = null;
        session.close();
    }

    public boolean isClosed() {
        return closed;
    }
}
