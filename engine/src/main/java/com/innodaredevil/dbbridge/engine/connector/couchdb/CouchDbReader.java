package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.net.http.HttpClient;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class CouchDbReader
    implements ConnectorLifecycle.BoundedReader<CouchDbDocument> {
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE =
        new TypeReference<>() {};

    private final CouchDbConfig.Settings settings;
    private final HttpClient client;
    private final CouchDbHttp http;
    private final Deque<CouchDbDocument> buffer = new ArrayDeque<>();
    private String lastDocId;
    private boolean exhausted;
    private CouchDbDocument pendingDocument;
    private boolean closed;

    CouchDbReader(ConnectorConfig config, Function<String, String> secretResolver) {
        this.settings = CouchDbConfig.parse(config, secretResolver);
        this.client = CouchDbConfig.createClient(settings);
        this.http = new CouchDbHttp(client, settings);
    }

    @Override
    public List<CouchDbDocument> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) {
            throw CouchDbErrors.dataError("COUCHDB_READER_CLOSED", "CouchDB reader is closed");
        }
        if (limit == null) {
            throw CouchDbErrors.dataError("COUCHDB_NULL_BATCH_LIMIT", "Batch limit is required");
        }
        List<CouchDbDocument> batch = new ArrayList<>();
        int totalBytes = 0;
        try {
            while (batch.size() < limit.maxRecords()) {
                CouchDbDocument doc = pendingDocument;
                if (doc != null) {
                    pendingDocument = null;
                } else {
                    doc = nextDocument();
                    if (doc == null) break;
                }
                int size = doc.serializedSize();
                if (size > limit.maxBytes()) {
                    throw CouchDbErrors.dataError("COUCHDB_RECORD_TOO_LARGE",
                        "CouchDB document exceeds batch byte limit");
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
            throw CouchDbErrors.dataError("COUCHDB_BATCH_TOO_LARGE", "Batch byte size overflowed");
        } catch (RuntimeException error) {
            close();
            throw CouchDbErrors.translate(error, "bounded read");
        }
    }

    private CouchDbDocument nextDocument() {
        while (buffer.isEmpty()) {
            if (exhausted) return null;
            fetchNextPage();
        }
        return buffer.pollFirst();
    }

    private void fetchNextPage() {
        String encodedDb = CouchDbHttp.encodePathSegment(settings.database());
        StringBuilder path = new StringBuilder("/")
            .append(encodedDb)
            .append("/_all_docs?include_docs=true&limit=")
            .append(settings.pageSize());
        if (lastDocId != null) {
            String startKeyJson = encodeJsonString(lastDocId);
            path.append("&startkey=")
                .append(CouchDbHttp.encodeQueryValue(startKeyJson))
                .append("&startkey_docid=")
                .append(CouchDbHttp.encodeQueryValue(lastDocId))
                .append("&skip=1");
        }
        JsonNode response = http.getJson(path.toString(), "document pagination");
        JsonNode rows = response.path("rows");
        if (!rows.isArray() || rows.isEmpty()) {
            exhausted = true;
            return;
        }
        int fetched = 0;
        for (JsonNode row : rows) {
            fetched++;
            JsonNode docNode = row.path("doc");
            if (docNode.isMissingNode() || docNode.isNull()) continue;
            String id = docNode.path("_id").asText(null);
            if (id == null || id.isBlank()) continue;
            lastDocId = id;
            String rev = docNode.path("_rev").asText(null);
            Map<String, Object> body = CouchDbHttp.mapper().convertValue(docNode, MAP_TYPE);
            body.remove("_id");
            if (settings.revisionPolicy() == CouchDbConfig.RevisionPolicy.STRIP_REV) {
                body.remove("_rev");
            }
            if (settings.attachmentPolicy() == CouchDbConfig.AttachmentPolicy.OMIT) {
                body.remove("_attachments");
            } else if (body.get("_attachments") instanceof Map<?, ?> rawAttachments) {
                Map<String, Object> stubs = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : rawAttachments.entrySet()) {
                    if (entry.getKey() instanceof String name
                        && entry.getValue() instanceof Map<?, ?> meta) {
                        Map<String, Object> clean = new LinkedHashMap<>();
                        meta.forEach((k, v) -> {
                            if (k instanceof String mk && !"data".equals(mk)) clean.put(mk, v);
                        });
                        stubs.put(name, clean);
                    }
                }
                body.put("_attachments", stubs);
            }
            buffer.addLast(new CouchDbDocument(id, rev, body));
        }
        if (fetched < settings.pageSize()) {
            exhausted = true;
        }
    }

    private static String encodeJsonString(String value) {
        try {
            return CouchDbHttp.mapper().writeValueAsString(value);
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw CouchDbErrors.dataError("COUCHDB_INVALID_DOC_ID",
                "CouchDB document ID could not be JSON-encoded");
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
        client.close();
    }

    public boolean isClosed() {
        return closed;
    }
}
