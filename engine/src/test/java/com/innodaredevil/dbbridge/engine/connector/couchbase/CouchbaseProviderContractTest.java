package com.innodaredevil.dbbridge.engine.connector.couchbase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.couchbase.client.java.Cluster;
import com.couchbase.client.java.Collection;
import com.couchbase.client.java.json.JsonObject;
import com.innodaredevil.dbbridge.engine.connector.Connector;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.ConnectorProviderContractTest;
import java.net.URI;
import java.net.URLEncoder;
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
class CouchbaseProviderContractTest
    extends ConnectorProviderContractTest<CouchbaseDiscovery, CouchbaseDocument> {
    private static final String BUCKET = "dbbridge";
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
    private CouchbaseReader reader;
    private CouchbaseWriter writer;
    private long doc1Cas;

    @BeforeAll
    void initCluster() throws Exception {
        connector = new CouchbaseConnector(id -> PASS);
        String mgmt = "http://" + COUCHBASE.getHost() + ":" + COUCHBASE.getMappedPort(8091);
        String n1ql = "http://" + COUCHBASE.getHost() + ":" + COUCHBASE.getMappedPort(8093);
        try (HttpClient client = HttpClient.newHttpClient()) {
            postForm(client, mgmt + "/pools/default", "memoryQuota=512&indexMemoryQuota=256", false);
            postForm(client, mgmt + "/node/controller/setupServices", "services=kv%2Cn1ql%2Cindex", false);
            postForm(client, mgmt + "/settings/web",
                "port=8091&username=" + USER + "&password=" + PASS, false);
            postForm(client, mgmt + "/settings/indexes", "storageMode=forestdb", true);
            String altPorts = "hostname=" + enc(COUCHBASE.getHost())
                + "&mgmt=" + COUCHBASE.getMappedPort(8091)
                + "&n1ql=" + COUCHBASE.getMappedPort(8093)
                + "&kv=" + COUCHBASE.getMappedPort(11210);
            putForm(client, mgmt + "/node/controller/setupAlternateAddresses/external", altPorts, true);
            postForm(client, mgmt + "/pools/default/buckets",
                "name=" + BUCKET + "&ramQuotaMB=256&bucketType=couchbase", true);
            waitForQuery(client, n1ql);
            runN1ql(client, n1ql, "CREATE PRIMARY INDEX IF NOT EXISTS ON `" + BUCKET + "`");
            runN1ql(client, n1ql,
                "UPSERT INTO `" + BUCKET + "` (KEY, VALUE) VALUES ('doc::1', {'name': 'alpha'})");
        }
        Cluster cluster = Cluster.connect(connectionString(), USER, PASS);
        try {
            doc1Cas = cluster.bucket(BUCKET).defaultCollection().get("doc::1").cas();
        } finally {
            cluster.disconnect();
        }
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

    private static void postForm(HttpClient client, String url, String form, boolean auth) throws Exception {
        sendForm(client, "POST", url, form, auth);
    }

    private static void putForm(HttpClient client, String url, String form, boolean auth) throws Exception {
        sendForm(client, "PUT", url, form, auth);
    }

    private static void sendForm(HttpClient client, String method, String url, String form, boolean auth) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .method(method, HttpRequest.BodyPublishers.ofString(form));
        if (auth) req.header("Authorization", AUTH);
        HttpResponse<String> res = client.send(req.build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 400) {
            throw new IllegalStateException("Couchbase init failed: " + method + " " + url + " -> "
                + res.statusCode() + " " + res.body());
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

    private String connectionString() {
        return "couchbase://" + COUCHBASE.getHost() + ":" + COUCHBASE.getMappedPort(11210);
    }

    @Override protected Connector connector() { return connector; }

    @Override
    protected ConnectorConfig validConfig() {
        return config(BUCKET, "_default", "UPSERT");
    }

    private ConnectorConfig config(String bucket, String collection, String conflict) {
        return new ConnectorConfig("couchbase",
            Map.of("connectionString", connectionString(),
                "bucket", bucket, "collection", collection,
                "username", USER, "conflictPolicy", conflict),
            new ConnectorConfig.SecretReference("cb-test"),
            Duration.ofSeconds(10));
    }

    @Override
    protected ConnectorConfig invalidConfig() {
        return new ConnectorConfig("couchbase",
            Map.of("connectionString", "couchbase://127.0.0.1:1",
                "bucket", BUCKET, "username", USER),
            new ConnectorConfig.SecretReference("cb-test"),
            Duration.ofSeconds(2));
    }

    @Override protected ConnectorLifecycle.BatchLimit batchLimit() {
        return new ConnectorLifecycle.BatchLimit(2, 256);
    }

    @Override protected void testConnection(ConnectorConfig config) { connector.testConnection(config); }
    @Override protected CouchbaseDiscovery discover(ConnectorConfig config) { return connector.discover(config); }
    @Override protected CouchbaseReader openReader(ConnectorConfig config) { return reader = connector.openReader(config); }
    @Override protected CouchbaseReader openFailingReader(ConnectorConfig config) {
        return reader = connector.openReader(config(BUCKET, "missing_col", "UPSERT"));
    }
    @Override protected CouchbaseReader openOversizedRecordReader(ConnectorConfig config) { return openReader(config); }
    @Override protected CouchbaseWriter openWriter(ConnectorConfig config) { return writer = connector.openWriter(config); }
    @Override protected CouchbaseWriter openFailingWriter(ConnectorConfig config) {
        return writer = connector.openWriter(config(BUCKET, "missing_col", "UPSERT"));
    }

    @Override
    protected List<CouchbaseDocument> sampleWriteBatch() {
        return List.of(new CouchbaseDocument("doc::100", 0L, Map.of("name", "gamma")));
    }

    @Override
    protected List<CouchbaseDocument> expectedReadRecords() {
        return List.of(new CouchbaseDocument("doc::1", doc1Cas, Map.of("name", "alpha")));
    }

    @Override
    protected List<CouchbaseDocument> oversizedWriteBatch(ConnectorLifecycle.BatchLimit limit) {
        return List.of(new CouchbaseDocument("doc::big", 0L,
            Map.of("name", "x".repeat(limit.maxBytes() + 1))));
    }

    @Override protected ToIntFunction<CouchbaseDocument> serializedSize() { return CouchbaseDocument::serializedSize; }

    @Override
    protected void assertWrittenBatch(List<CouchbaseDocument> expected) {
        Cluster cluster = Cluster.connect(connectionString(), USER, PASS);
        try {
            Collection col = cluster.bucket(BUCKET).defaultCollection();
            JsonObject content = col.get("doc::100").contentAsObject();
            assertEquals("gamma", content.getString("name"));
        } finally {
            cluster.disconnect();
        }
    }

    @Override
    protected void assertNoPartialWrite() {
        Cluster cluster = Cluster.connect(connectionString(), USER, PASS);
        try {
            Collection col = cluster.bucket(BUCKET).defaultCollection();
            assertFalse(col.exists("doc::big").exists());
        } finally {
            cluster.disconnect();
        }
    }

    @Override protected void assertReaderReleased() { assertTrue(reader == null || reader.isClosed()); }
    @Override protected void assertWriterReleased() { assertTrue(writer == null || writer.isClosed()); }
    @Override protected void invokeFailureScenario() { connector.testConnection(invalidConfig()); }
}
