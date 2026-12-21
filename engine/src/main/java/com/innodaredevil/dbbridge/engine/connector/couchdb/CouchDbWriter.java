package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.fasterxml.jackson.databind.JsonNode;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class CouchDbWriter
    implements ConnectorLifecycle.BoundedWriter<CouchDbDocument> {
    private final CouchDbConfig.Settings settings;
    private final HttpClient client;
    private final CouchDbHttp http;
    private boolean closed;

    CouchDbWriter(ConnectorConfig config, Function<String, String> secretResolver) {
        this.settings = CouchDbConfig.parse(config, secretResolver);
        this.client = CouchDbConfig.createClient(settings);
        this.http = new CouchDbHttp(client, settings);
    }

    @Override
    public void write(
        List<CouchDbDocument> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (closed) {
            throw CouchDbErrors.dataError("COUCHDB_WRITER_CLOSED", "CouchDB writer is closed");
        }
        if (records == null) {
            throw CouchDbErrors.dataError("COUCHDB_NULL_BATCH", "Batch is required");
        }
        if (limit == null) {
            throw CouchDbErrors.dataError("COUCHDB_NULL_BATCH_LIMIT", "Batch limit is required");
        }
        if (records.isEmpty()) return;
        validateBatch(records, limit);
        boolean includeRev =
            settings.revisionPolicy() == CouchDbConfig.RevisionPolicy.PRESERVE_REV
                || settings.conflictPolicy() == CouchDbConfig.ConflictPolicy.NEW_EDITS_FALSE;
        List<Map<String, Object>> docs = new ArrayList<>(records.size());
        for (CouchDbDocument record : records) {
            docs.add(record.toJsonMap(includeRev));
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("docs", docs);
        if (settings.conflictPolicy() == CouchDbConfig.ConflictPolicy.NEW_EDITS_FALSE) {
            payload.put("new_edits", false);
        }
        String encodedDb = CouchDbHttp.encodePathSegment(settings.database());
        JsonNode result = http.postJson("/" + encodedDb + "/_bulk_docs", payload, "bulk write");
        verifyBulkResults(result);
    }

    private void validateBatch(
        List<CouchDbDocument> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (records.size() > limit.maxRecords()) {
            throw CouchDbErrors.dataError("COUCHDB_BATCH_TOO_LARGE",
                "CouchDB batch exceeds maximum record count");
        }
        int envelopeBytes = settings.conflictPolicy()
            == CouchDbConfig.ConflictPolicy.NEW_EDITS_FALSE
            ? "{\"docs\":[],\"new_edits\":false}".length()
            : "{\"docs\":[]}".length();
        int totalBytes = envelopeBytes + Math.max(0, records.size() - 1); // comma separators
        for (CouchDbDocument record : records) {
            if (record == null) {
                throw CouchDbErrors.dataError("COUCHDB_NULL_RECORD",
                    "CouchDB document must not be null");
            }
            if (settings.conflictPolicy() == CouchDbConfig.ConflictPolicy.NEW_EDITS_FALSE
                && (record.rev() == null || record.rev().isBlank())) {
                throw CouchDbErrors.dataError("COUCHDB_MISSING_REV",
                    "CouchDB NEW_EDITS_FALSE requires every document to have a _rev");
            }
            int size = record.serializedSize();
            if (size > limit.maxBytes()) {
                throw CouchDbErrors.dataError("COUCHDB_RECORD_TOO_LARGE",
                    "CouchDB document exceeds batch byte limit");
            }
            try {
                totalBytes = Math.addExact(totalBytes, size);
            } catch (ArithmeticException error) {
                throw CouchDbErrors.dataError("COUCHDB_BATCH_TOO_LARGE",
                    "CouchDB batch byte size overflowed");
            }
            if (totalBytes > limit.maxBytes()) {
                throw CouchDbErrors.dataError("COUCHDB_BATCH_TOO_LARGE",
                    "CouchDB batch exceeds maximum byte limit");
            }
        }
    }

    private static void verifyBulkResults(JsonNode result) {
        if (!result.isArray()) return;
        int conflicts = 0;
        int otherErrors = 0;
        for (JsonNode entry : result) {
            String error = entry.path("error").asText(null);
            if (error == null || error.isBlank()) continue;
            if ("conflict".equalsIgnoreCase(error)) {
                conflicts++;
            } else {
                otherErrors++;
            }
        }
        if (conflicts > 0 || otherErrors > 0) {
            String code = conflicts > 0 ? "COUCHDB_BULK_CONFLICT" : "COUCHDB_BULK_PARTIAL_FAILURE";
            throw new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                code,
                false,
                "CouchDB _bulk_docs reported " + conflicts
                    + " conflict(s) and " + otherErrors + " error(s)");
        }
    }

    @Override
    public void flush() {
        if (closed) {
            throw CouchDbErrors.dataError("COUCHDB_WRITER_CLOSED", "CouchDB writer is closed");
        }
        String encodedDb = CouchDbHttp.encodePathSegment(settings.database());
        http.getJson("/" + encodedDb, "flush check");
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
