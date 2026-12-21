package com.innodaredevil.dbbridge.engine.connector.couchdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CouchDbLiveContractTest
    extends ConnectorProviderContractTest<CouchDbDiscovery, CouchDbDocument> {
    private static final String USER = "admin";
    private static final String PASS = "password";
    private static final String AUTH = "Basic " + Base64.getEncoder()
        .encodeToString((USER + ":" + PASS).getBytes(StandardCharsets.UTF_8));
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Container
    private static final GenericContainer<?> COUCHDB = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_COUCHDB_IMAGE", "couchdb:3.4"))
        .withEnv("COUCHDB_USER", USER)
        .withEnv("COUCHDB_PASSWORD", PASS)
        .withExposedPorts(5984)
        .waitingFor(Wait.forHttp("/_up").forPort(5984).forStatusCode(200));

    private CouchDbConnector connector;
    private CouchDbReader reader;
    private CouchDbWriter writer;
    private String rev1;
    private String rev2;

    @BeforeAll
    void seedDatabase() throws Exception {
        connector = new CouchDbConnector(id -> PASS);
        String base = baseUrl();
        try (HttpClient client = HttpClient.newHttpClient()) {
            put(client, base + "/sample_read", "");
            put(client, base + "/sample_write", "");
            rev1 = putDoc(client, base + "/sample_read/d1", Map.of("name", "alpha"));
            rev2 = putDoc(client, base + "/sample_read/d2", Map.of("name", "beta"));
        }
    }

    private String baseUrl() {
        return "http://" + COUCHDB.getHost() + ":" + COUCHDB.getMappedPort(5984);
    }

    private static void put(HttpClient client, String url, String body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
            .header("Authorization", AUTH)
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(body))
            .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400 && res.statusCode() != 412) {
            throw new IllegalStateException("CouchDB setup failed: " + res.statusCode() + " " + res.body());
        }
    }

    private static String putDoc(HttpClient client, String url, Map<String, Object> body) throws Exception {
        String json = MAPPER.writeValueAsString(body);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
            .header("Authorization", AUTH)
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(json))
            .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        return MAPPER.readTree(res.body()).path("rev").asText();
    }

    @Override protected Connector connector() { return connector; }

    @Override
    protected ConnectorConfig validConfig() {
        return config("sample_read");
    }

    private ConnectorConfig config(String db) {
        return new ConnectorConfig("couchdb",
            Map.of("host", COUCHDB.getHost(),
                "port", String.valueOf(COUCHDB.getMappedPort(5984)),
                "database", db, "username", USER),
            new ConnectorConfig.SecretReference("couchdb-test"),
            Duration.ofSeconds(5));
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return new ConnectorConfig("couchdb",
            Map.of("host", "127.0.0.1", "port", "1", "database", "sample_read"),
            null, Duration.ofSeconds(2));
    }

    @Override protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(2, 512);
    }

    @Override protected void testConnection(ConnectorConfig config) { connector.testConnection(config); }
    @Override protected CouchDbDiscovery discover(ConnectorConfig config) { return connector.discover(config); }
    @Override protected CouchDbReader openReader(ConnectorConfig config) { return reader = connector.openReader(config); }
    @Override protected CouchDbReader openFailingReader(ConnectorConfig config) { return reader = connector.openReader(config("missing_db")); }
    @Override protected CouchDbReader openOversizedRecordReader(ConnectorConfig config) { return openReader(config); }
    @Override protected CouchDbWriter openWriter(ConnectorConfig config) { return writer = connector.openWriter(config("sample_write")); }
    @Override protected CouchDbWriter openFailingWriter(ConnectorConfig config) { return writer = connector.openWriter(config("missing_db")); }

    @Override
    protected List<CouchDbDocument> sampleWriteBatch() {
        return List.of(new CouchDbDocument("w1", null, Map.of("name", "gamma")));
    }

    @Override
    protected List<CouchDbDocument> expectedReadRecords() {
        return List.of(
            new CouchDbDocument("d1", rev1, Map.of("name", "alpha")),
            new CouchDbDocument("d2", rev2, Map.of("name", "beta")));
    }

    @Override
    protected List<CouchDbDocument> oversizedWriteBatch(ConnectorLifecycle.BatchLimit limit) {
        return List.of(new CouchDbDocument("big", null, Map.of("name", "x".repeat(limit.maxBytes() + 1))));
    }

    @Override protected ToIntFunction<CouchDbDocument> serializedSize() { return CouchDbDocument::serializedSize; }

    @Override
    protected void assertWrittenBatch(List<CouchDbDocument> expected) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl() + "/sample_write/w1"))
                .header("Authorization", AUTH).GET().build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, res.statusCode());
            assertEquals("gamma", MAPPER.readTree(res.body()).path("name").asText());
        } catch (Exception error) {
            throw new AssertionError(error);
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl() + "/sample_write/big"))
                .header("Authorization", AUTH).GET().build();
            assertEquals(404, client.send(req, HttpResponse.BodyHandlers.ofString()).statusCode());
        } catch (Exception error) {
            throw new AssertionError(error);
        }
    }

    @Override protected void assertReaderReleased() { assertTrue(reader == null || reader.isClosed()); }
    @Override protected void assertWriterReleased() { assertTrue(writer == null || writer.isClosed()); }
    @Override protected void invokeFailureScenario() { connector.testConnection(invalidConfig()); }
}
