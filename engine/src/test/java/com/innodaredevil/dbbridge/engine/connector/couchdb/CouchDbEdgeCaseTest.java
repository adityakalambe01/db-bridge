package com.innodaredevil.dbbridge.engine.connector.couchdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CouchDbEdgeCaseTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private HttpServer server;
    private int port;
    private CouchDbConnector connector;
    private final AtomicReference<JsonNode> lastBulkRequest = new AtomicReference<>();
    private final AtomicReference<String> bulkErrorMode = new AtomicReference<>("none");

    @BeforeEach
    void startServer() throws IOException {
        lastBulkRequest.set(null);
        bulkErrorMode.set("none");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        port = server.getAddress().getPort();
        server.createContext("/", this::handle);
        server.start();
        connector = new CouchDbConnector(id -> "secret");
    }

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getRawQuery();
        if ("/edge_db/_all_docs".equals(path)) {
            List<Map<String, Object>> page = (query != null && query.contains("skip=1"))
                ? List.of(row("d3", "1-c", "gamma", false))
                : List.of(row("d1", "1-a", "alpha", true), row("d2", "1-b", "beta", false));
            sendJson(exchange, 200, Map.of("rows", page));
        } else if ("/edge_db/_bulk_docs".equals(path)) {
            JsonNode payload = MAPPER.readTree(exchange.getRequestBody());
            lastBulkRequest.set(payload);
            List<Map<String, Object>> response = new ArrayList<>();
            for (JsonNode doc : payload.path("docs")) {
                String id = doc.path("_id").asText();
                if ("forbidden".equals(bulkErrorMode.get()) && "d2".equals(id)) {
                    response.add(Map.of("id", id, "error", "forbidden", "reason", "denied"));
                } else {
                    response.add(Map.of("ok", true, "id", id, "rev", "2-x"));
                }
            }
            sendJson(exchange, 201, response);
        } else {
            sendJson(exchange, 404, Map.of("error", "not_found"));
        }
    }

    private static Map<String, Object> row(
        String id, String rev, String name, boolean withAttachment
    ) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("_id", id);
        doc.put("_rev", rev);
        doc.put("name", name);
        if (withAttachment) {
            doc.put("_attachments", Map.of("note.txt", Map.of(
                "content_type", "text/plain", "length", 4, "data", "aGk=")));
        }
        return Map.of("doc", doc);
    }

    private static void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = MAPPER.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private ConnectorConfig config(Map<String, String> extra) {
        Map<String, String> options = new LinkedHashMap<>();
        options.put("host", "127.0.0.1");
        options.put("port", String.valueOf(port));
        options.put("database", "edge_db");
        options.put("pageSize", "2");
        options.putAll(extra);
        return new ConnectorConfig("couchdb", options, null, Duration.ofSeconds(5));
    }

    @Test
    @SuppressWarnings("unchecked")
    void paginatesAcrossPagesAndSanitizesAttachmentsByPolicy() {
        List<CouchDbDocument> docs = new ArrayList<>();
        try (CouchDbReader reader = connector.openReader(
            config(Map.of("revisionPolicy", "STRIP_REV", "attachmentPolicy", "METADATA_ONLY")))) {
            while (true) {
                List<CouchDbDocument> batch = reader.readBatch(
                    new ConnectorLifecycle.BatchLimit(2, 4096));
                if (batch.isEmpty()) break;
                docs.addAll(batch);
            }
        }
        assertEquals(List.of("d1", "d2", "d3"), docs.stream().map(CouchDbDocument::id).toList());
        assertFalse(docs.getFirst().body().containsKey("_rev"));
        Map<String, Object> attachments = (Map<String, Object>) docs.getFirst().body().get("_attachments");
        Map<String, Object> meta = (Map<String, Object>) attachments.get("note.txt");
        assertEquals("text/plain", meta.get("content_type"));
        assertFalse(meta.containsKey("data"));
    }

    @Test
    void omitsAttachmentsWhenConfigured() {
        try (CouchDbReader reader = connector.openReader(
            config(Map.of("attachmentPolicy", "OMIT")))) {
            List<CouchDbDocument> batch = reader.readBatch(
                new ConnectorLifecycle.BatchLimit(2, 4096));
            assertFalse(batch.getFirst().body().containsKey("_attachments"));
        }
    }

    @Test
    void enforcesNewEditsFalseRevRequirementAndSendsFlag() {
        ConnectorConfig cfg = config(Map.of("conflictPolicy", "NEW_EDITS_FALSE"));
        try (CouchDbWriter writer = connector.openWriter(cfg)) {
            ConnectorException missing = assertThrows(ConnectorException.class,
                () -> writer.write(List.of(new CouchDbDocument("d1", null, Map.of("name", "a"))),
                    new ConnectorLifecycle.BatchLimit(2, 4096)));
            assertEquals("COUCHDB_MISSING_REV", missing.vendorCode());
            writer.write(List.of(new CouchDbDocument("d1", "1-a", Map.of("name", "a"))),
                new ConnectorLifecycle.BatchLimit(2, 4096));
        }
        assertTrue(lastBulkRequest.get().path("new_edits").asBoolean(true) == false);
    }

    @Test
    void reportsNonConflictBulkFailureAndClosedHandles() {
        bulkErrorMode.set("forbidden");
        try (CouchDbWriter writer = connector.openWriter(config(Map.of()))) {
            ConnectorException error = assertThrows(ConnectorException.class,
                () -> writer.write(List.of(
                    new CouchDbDocument("d1", null, Map.of("name", "a")),
                    new CouchDbDocument("d2", null, Map.of("name", "b"))),
                    new ConnectorLifecycle.BatchLimit(5, 4096)));
            assertEquals("COUCHDB_BULK_PARTIAL_FAILURE", error.vendorCode());
        }
        CouchDbReader closedReader = connector.openReader(config(Map.of()));
        closedReader.close();
        assertEquals("COUCHDB_READER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedReader.readBatch(new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
        CouchDbWriter closedWriter = connector.openWriter(config(Map.of()));
        closedWriter.close();
        assertEquals("COUCHDB_WRITER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> closedWriter.write(List.of(),
                    new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
    }
}
