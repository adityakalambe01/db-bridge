package com.innodaredevil.dbbridge.engine.connector.couchbase;

import com.couchbase.client.java.Collection;
import com.couchbase.client.java.json.JsonObject;
import com.couchbase.client.java.kv.InsertOptions;
import com.couchbase.client.java.kv.UpsertOptions;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.util.List;
import java.util.function.Function;

public final class CouchbaseWriter
    implements ConnectorLifecycle.BoundedWriter<CouchbaseDocument> {
    private final CouchbaseConfig.Settings settings;
    private final CouchbaseConfig.ClusterSession session;
    private final Collection collection;
    private boolean closed;

    CouchbaseWriter(ConnectorConfig config, Function<String, String> secretResolver) {
        this.settings = CouchbaseConfig.parse(config, secretResolver);
        this.session = CouchbaseConfig.openCluster(settings);
        try {
            this.collection = session.cluster()
                .bucket(settings.bucket())
                .scope(settings.scope())
                .collection(settings.collection());
        } catch (RuntimeException error) {
            close();
            throw CouchbaseErrors.translate(error, "opening collection");
        }
    }

    @Override
    public void write(
        List<CouchbaseDocument> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (closed) {
            throw CouchbaseErrors.dataError("COUCHBASE_WRITER_CLOSED",
                "Couchbase writer is closed");
        }
        if (records == null) {
            throw CouchbaseErrors.dataError("COUCHBASE_NULL_BATCH", "Batch is required");
        }
        if (limit == null) {
            throw CouchbaseErrors.dataError("COUCHBASE_NULL_BATCH_LIMIT",
                "Batch limit is required");
        }
        if (records.isEmpty()) return;
        validateBatch(records, limit);
        int failed = 0;
        ConnectorException firstError = null;
        for (CouchbaseDocument doc : records) {
            try {
                JsonObject json = JsonObject.from(doc.body());
                if (settings.conflictPolicy() == CouchbaseConfig.ConflictPolicy.INSERT_ONLY) {
                    collection.insert(doc.id(), json,
                        InsertOptions.insertOptions().timeout(settings.timeout()));
                } else {
                    collection.upsert(doc.id(), json,
                        UpsertOptions.upsertOptions().timeout(settings.timeout()));
                }
            } catch (RuntimeException error) {
                if (firstError == null) {
                    firstError = CouchbaseErrors.translate(error, "document write");
                }
                failed++;
            }
        }
        if (failed > 0) {
            throw new ConnectorException(
                firstError.category(),
                "COUCHBASE_PARTIAL_WRITE",
                firstError.retryable(),
                "Couchbase write failed for " + failed + " document(s)",
                firstError);
        }
    }

    private void validateBatch(
        List<CouchbaseDocument> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (records.size() > limit.maxRecords()) {
            throw CouchbaseErrors.dataError("COUCHBASE_BATCH_TOO_LARGE",
                "Couchbase batch exceeds maximum record count");
        }
        int totalBytes = 0;
        for (CouchbaseDocument doc : records) {
            if (doc == null) {
                throw CouchbaseErrors.dataError("COUCHBASE_NULL_RECORD",
                    "Couchbase document must not be null");
            }
            int size = doc.serializedSize();
            if (size > limit.maxBytes()) {
                throw CouchbaseErrors.dataError("COUCHBASE_RECORD_TOO_LARGE",
                    "Couchbase document exceeds batch byte limit");
            }
            try {
                totalBytes = Math.addExact(totalBytes, size);
            } catch (ArithmeticException error) {
                throw CouchbaseErrors.dataError("COUCHBASE_BATCH_TOO_LARGE",
                    "Couchbase batch byte size overflowed");
            }
            if (totalBytes > limit.maxBytes()) {
                throw CouchbaseErrors.dataError("COUCHBASE_BATCH_TOO_LARGE",
                    "Couchbase batch exceeds maximum byte limit");
            }
        }
    }

    @Override
    public void flush() {
        if (closed) {
            throw CouchbaseErrors.dataError("COUCHBASE_WRITER_CLOSED",
                "Couchbase writer is closed");
        }
        try {
            session.cluster().waitUntilReady(settings.timeout());
        } catch (RuntimeException error) {
            throw CouchbaseErrors.translate(error, "flush");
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
        session.close();
    }

    public boolean isClosed() {
        return closed;
    }
}
