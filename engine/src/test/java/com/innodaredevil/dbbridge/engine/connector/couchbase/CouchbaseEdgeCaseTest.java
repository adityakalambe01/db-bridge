package com.innodaredevil.dbbridge.engine.connector.couchbase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CouchbaseEdgeCaseTest {
    private static final String BUCKET = "dbbridge_edge";
    private static final String USER = "Administrator";
    private static final String PASS = "password";
    private static final String AUTH = "Basic " + Base64.getEncoder()
        .encodeToString((USER + ":" + PASS).getBytes(StandardCharsets.UTF_8));

    @Container
    private static final GenericContainer<?> COUCHBASE = new GenericContainer<>(
        System.getenv().getOrDefault("DBBRIDGE_TEST_COUCHBASE_IMAGE", "couchbase:community"))
        .withExposedPorts(8091, 8093, 11210)
        .waitingFor(Wait.forHttp("/pools").forPort(8091).forStatusCode(200))
        .withStartupTimeout(Duration.ofMinutes(3));

    private CouchbaseConnector connector;

    @BeforeAll
    void initCluster() throws Exception {
        connector = new CouchbaseConnector(id -> PASS);
        String mgmt = "http://" + COUCHBASE.getHost() + ":" + COUCHBASE.getMappedPort(8091);
        String n1ql = "http://" + COUCHBASE.getHost() + ":" + COUCHBASE.getMappedPort(8093);
        try (HttpClient client = HttpClient.newHttpClient()) {
            sendForm(client, "POST", mgmt + "/pools/default",
                "memoryQuota=512&indexMemoryQuota=256", false);
            sendForm(client, "POST", mgmt + "/node/controller/setupServices",
                "services=kv%2Cn1ql%2Cindex", false);
            sendForm(client, "POST", mgmt + "/settings/web",
                "port=8091&username=" + USER + "&password=" + PASS, false);
            sendForm(client, "POST", mgmt + "/settings/indexes", "storageMode=forestdb", true);
            String altPorts = "hostname=" + enc(COUCHBASE.getHost())
                + "&mgmt=" + COUCHBASE.getMappedPort(8091)
                + "&n1ql=" + COUCHBASE.getMappedPort(8093)
                + "&kv=" + COUCHBASE.getMappedPort(11210);
            sendForm(client, "PUT",
                mgmt + "/node/controller/setupAlternateAddresses/external", altPorts, true);
            sendForm(client, "POST", mgmt + "/pools/default/buckets",
                "name=" + BUCKET + "&ramQuotaMB=256&bucketType=couchbase", true);
            waitForQuery(client, n1ql);
            runN1ql(client, n1ql, "CREATE PRIMARY INDEX IF NOT EXISTS ON `" + BUCKET + "`");
        }
    }

    private ConnectorConfig config(Map<String, String> extra) {
        Map<String, String> options = new LinkedHashMap<>();
        options.put("connectionString",
            "couchbase://" + COUCHBASE.getHost() + ":" + COUCHBASE.getMappedPort(11210));
        options.put("bucket", BUCKET);
        options.put("collection", "_default");
        options.put("username", USER);
        options.putAll(extra);
        return new ConnectorConfig("couchbase", options,
            new ConnectorConfig.SecretReference("cb-edge"), Duration.ofSeconds(10));
    }

    @Test
    void discoversScopesAndCollections() {
        CouchbaseDiscovery discovery = connector.discover(config(Map.of()));
        assertEquals(BUCKET, discovery.bucket());
        assertTrue(discovery.scopes().stream()
            .anyMatch(scope -> "_default".equals(scope.name())
                && scope.collections().contains("_default")));
    }

    @Test
    void roundTripsNestedJsonPaginatesAndEnforcesInsertOnlyConflict() {
        Map<String, Object> nested = Map.of(
            "name", "nested", "count", 3, "active", true,
            "items", List.of("a", "b"));
        try (CouchbaseWriter writer = connector.openWriter(
            config(Map.of("conflictPolicy", "UPSERT")))) {
            writer.write(List.of(
                new CouchbaseDocument("edge::1", 0L, nested),
                new CouchbaseDocument("edge::2", 0L, Map.of("name", "second"))),
                new ConnectorLifecycle.BatchLimit(5, 4096));
        }
        try (CouchbaseWriter writer = connector.openWriter(
            config(Map.of("conflictPolicy", "INSERT_ONLY")))) {
            ConnectorException error = assertThrows(ConnectorException.class,
                () -> writer.write(List.of(
                    new CouchbaseDocument("edge::1", 0L, Map.of("name", "dup")),
                    new CouchbaseDocument("edge::3", 0L, Map.of("name", "inserted"))),
                    new ConnectorLifecycle.BatchLimit(5, 4096)));
            assertEquals("COUCHBASE_PARTIAL_WRITE", error.vendorCode());
        }
        List<CouchbaseDocument> docs = List.of();
        for (int attempt = 0; attempt < 20; attempt++) {
            List<CouchbaseDocument> current = new ArrayList<>();
            try (CouchbaseReader reader = connector.openReader(config(Map.of("pageSize", "1")))) {
                while (true) {
                    List<CouchbaseDocument> page = reader.readBatch(
                        new ConnectorLifecycle.BatchLimit(1, 4096));
                    if (page.isEmpty()) break;
                    current.addAll(page);
                }
            }
            docs = current;
            if (docs.size() == 3) break;
            try {
                Thread.sleep(250);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError(interrupted);
            }
        }
        assertEquals(List.of("edge::1", "edge::2", "edge::3"),
            docs.stream().map(CouchbaseDocument::id).toList());
        assertTrue(docs.getFirst().cas() > 0L);
        assertEquals(List.of("a", "b"), docs.getFirst().body().get("items"));
    }

    @Test
    void rejectsOperationsAfterClose() {
        CouchbaseReader reader = connector.openReader(config(Map.of()));
        reader.close();
        assertTrue(reader.isClosed());
        assertEquals("COUCHBASE_READER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> reader.readBatch(new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
        CouchbaseWriter writer = connector.openWriter(config(Map.of()));
        writer.close();
        assertTrue(writer.isClosed());
        assertEquals("COUCHBASE_WRITER_CLOSED",
            assertThrows(ConnectorException.class,
                () -> writer.write(List.of(),
                    new ConnectorLifecycle.BatchLimit(1, 256)))
                .vendorCode());
    }

    private static void waitForQuery(HttpClient client, String n1ql) throws Exception {
        for (int i = 0; i < 60; i++) {
            try {
                runN1ql(client, n1ql, "SELECT 1");
                return;
            } catch (Exception ignored) {
                Thread.sleep(1000);
            }
        }
        throw new IllegalStateException("Couchbase query service did not become ready");
    }

    private static void sendForm(
        HttpClient client, String method, String url, String form, boolean auth
    ) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .method(method, HttpRequest.BodyPublishers.ofString(form));
        if (auth) req.header("Authorization", AUTH);
        HttpResponse<String> res = client.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400) {
            throw new IllegalStateException("Couchbase init failed: " + res.statusCode() + " " + res.body());
        }
    }

    private static void runN1ql(HttpClient client, String n1ql, String statement) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(n1ql + "/query/service"))
            .header("Authorization", AUTH)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString("statement=" + enc(statement)))
            .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400 || res.body().contains("\"errors\"")) {
            throw new IllegalStateException("N1QL failed: " + res.statusCode() + " " + res.body());
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
