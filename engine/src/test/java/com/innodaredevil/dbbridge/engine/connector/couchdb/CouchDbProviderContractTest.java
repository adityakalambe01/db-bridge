package com.innodaredevil.dbbridge.engine.connector.couchdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CouchDbProviderContractTest
    extends ConnectorProviderContractTest<CouchDbDiscovery, CouchDbDocument> {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private HttpServer server;
    private int port;
    private final List<CouchDbDocument> written = new CopyOnWriteArrayList<>();
    private final AtomicBoolean failNext = new AtomicBoolean();
    private final AtomicBoolean conflictMode = new AtomicBoolean();
    private CouchDbReader lastReader;
    private CouchDbWriter lastWriter;
    private CouchDbConnector connector;

    @BeforeEach
    void startStubServer() throws IOException {
        written.clear();
        failNext.set(false);
        conflictMode.set(false);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        port = server.getAddress().getPort();
        server.createContext("/", this::handle);
        server.start();
        connector = new CouchDbConnector(id -> "secret");
    }

    @AfterEach
    void stopStubServer() {
        if (server != null) server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        if (failNext.getAndSet(false)) {
            sendJson(exchange, 503, Map.of("error", "unavailable"));
            return;
        }
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getRawQuery();
        if ("/_up".equals(path)) {
            sendJson(exchange, 200, Map.of("status", "ok"));
        } else if ("/_all_dbs".equals(path)) {
            sendJson(exchange, 200, List.of("sample_db"));
        } else if ("/sample_db".equals(path)) {
            sendJson(exchange, 200, Map.of("db_name", "sample_db", "doc_count", 2, "update_seq", "2-abc"));
        } else if ("/sample_db/_all_docs".equals(path)) {
            List<Map<String, Object>> rows = (query != null && query.contains("skip=1"))
                ? List.of() : List.of(
                    Map.of("doc", Map.of("_id", "d1", "_rev", "1-a", "name", "alpha")),
                    Map.of("doc", Map.of("_id", "d2", "_rev", "1-b", "name", "beta")));
            sendJson(exchange, 200, Map.of("rows", rows));
        } else if ("/sample_db/_bulk_docs".equals(path)) {
            JsonNode root = MAPPER.readTree(exchange.getRequestBody());
            List<Map<String, Object>> response = new ArrayList<>();
            for (JsonNode doc : root.path("docs")) {
                String id = doc.path("_id").asText();
                if (conflictMode.get() && "d2".equals(id)) {
                    response.add(Map.of("id", id, "error", "conflict", "reason", "Document update conflict."));
                } else {
                    written.add(new CouchDbDocument(id, doc.path("_rev").asText(null),
                        Map.of("name", doc.path("name").asText())));
                    response.add(Map.of("ok", true, "id", id, "rev", "1-x"));
                }
            }
            sendJson(exchange, 201, response);
        } else {
            sendJson(exchange, 404, Map.of("error", "not_found"));
        }
    }

    private static void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = MAPPER.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @Override protected Connector connector() { return connector; }
    @Override protected ConnectorConfig validConfig() {
        return new ConnectorConfig("couchdb",
            Map.of("host", "127.0.0.1", "port", String.valueOf(port), "database", "sample_db"),
            null, Duration.ofSeconds(5));
    }
    @Override protected ConnectorConfig invalidConfig() {
        return new ConnectorConfig("couchdb",
            Map.of("host", "127.0.0.1", "port", String.valueOf(port), "database", "INVALID"),
            null, Duration.ofSeconds(5));
    }
    @Override protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(10, 4096);
    }
    @Override protected void testConnection(ConnectorConfig config) { connector.testConnection(config); }
    @Override protected CouchDbDiscovery discover(ConnectorConfig config) { return connector.discover(config); }
    @Override protected ConnectorLifecycle.BoundedReader<CouchDbDocument> openReader(ConnectorConfig config) {
        return lastReader = connector.openReader(config);
    }
    @Override protected ConnectorLifecycle.BoundedReader<CouchDbDocument> openFailingReader(ConnectorConfig config) {
        failNext.set(true);
        return lastReader = connector.openReader(config);
    }
    @Override protected ConnectorLifecycle.BoundedReader<CouchDbDocument> openOversizedRecordReader(ConnectorConfig config) {
        return lastReader = connector.openReader(config);
    }
    @Override protected ConnectorLifecycle.BoundedWriter<CouchDbDocument> openWriter(ConnectorConfig config) {
        return lastWriter = connector.openWriter(config);
    }
    @Override protected ConnectorLifecycle.BoundedWriter<CouchDbDocument> openFailingWriter(ConnectorConfig config) {
        failNext.set(true);
        return lastWriter = connector.openWriter(config);
    }
    @Override protected List<CouchDbDocument> sampleWriteBatch() {
        return List.of(
            new CouchDbDocument("d1", null, Map.of("name", "alpha")),
            new CouchDbDocument("d2", null, Map.of("name", "beta")));
    }
    @Override protected List<CouchDbDocument> expectedReadRecords() {
        return List.of(
            new CouchDbDocument("d1", "1-a", Map.of("name", "alpha")),
            new CouchDbDocument("d2", "1-b", Map.of("name", "beta")));
    }
    @Override protected List<CouchDbDocument> oversizedWriteBatch(ConnectorLifecycle.BatchLimit limit) {
        return List.of(new CouchDbDocument("big", null, Map.of("name", "x".repeat(limit.maxBytes()))));
    }
    @Override protected ToIntFunction<CouchDbDocument> serializedSize() { return CouchDbDocument::serializedSize; }
    @Override protected void assertWrittenBatch(List<CouchDbDocument> expected) { assertEquals(expected, written); }
    @Override protected void assertNoPartialWrite() { assertTrue(written.isEmpty()); }
    @Override protected void assertReaderReleased() { assertTrue(lastReader == null || lastReader.isClosed()); }
    @Override protected void assertWriterReleased() { assertTrue(lastWriter == null || lastWriter.isClosed()); }
    @Override protected void invokeFailureScenario() { failNext.set(true); connector.testConnection(validConfig()); }

    @Test
    void reportsPartialBulkDocConflictExplicitly() {
        conflictMode.set(true);
        try (CouchDbWriter writer = connector.openWriter(validConfig())) {
            ConnectorException error = assertThrows(ConnectorException.class,
                () -> writer.write(sampleWriteBatch(), batchLimit()));
            assertEquals("COUCHDB_BULK_CONFLICT", error.vendorCode());
        }
        assertEquals(1, written.size());
    }
}
