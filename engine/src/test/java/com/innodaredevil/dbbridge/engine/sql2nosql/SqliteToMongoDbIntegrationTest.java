package com.innodaredevil.dbbridge.engine.sql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.DuplicatePolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.FieldMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.IdStrategy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Container-backed SQLite -> MongoDB integration test.
 * Skipped automatically when Docker is unavailable; runs in Docker-enabled CI/local suites.
 */
@Testcontainers(disabledWithoutDocker = true)
class SqliteToMongoDbIntegrationTest {
    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    @TempDir
    Path tempDir;

    @Test
    void migratesSqliteRowsToMongoAndHandlesIdempotentRetry() throws Exception {
        Path dbFile = tempDir.resolve("orders.db");
        String jdbcUrl = "jdbc:sqlite:" + dbFile.toAbsolutePath();
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE orders (id INTEGER PRIMARY KEY, total TEXT, secret TEXT)");
            stmt.execute("INSERT INTO orders VALUES (1, '42.99', 'hide-me'), (2, '10.00', 'hide-me-2')");
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(jdbcUrl);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, total, secret FROM orders ORDER BY id")) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("total", new BigDecimal(rs.getString("total")));
                row.put("secret", rs.getString("secret"));
                rows.add(row);
            }
        }

        TableMapping mapping = new TableMapping(
            "", "orders", "orders", List.of("id"), IdStrategy.SCALAR_KEY, true,
            List.of(
                new FieldMapping("total", "amount", true, null, null),
                new FieldMapping("secret", null, false, null, null)),
            Map.of());

        try (MongoClient client = MongoClients.create(MONGO.getReplicaSetUrl())) {
            MongoDatabase db = client.getDatabase("dbbridge_test");
            MongoCollection<Document> coll = db.getCollection("orders");
            SqlToDocumentExecutor.DocumentBatchWriter writer = (name, batch) ->
                MongoBulkDocumentWriter.write(coll, batch, DuplicatePolicy.UPSERT, false);

            var first = SqlToDocumentExecutor.executeTable(
                "sqlite", "mongodb", mapping, rows, writer, 10, 1024 * 1024, false, 2);
            var retry = SqlToDocumentExecutor.executeTable(
                "sqlite", "mongodb", mapping, rows, writer, 10, 1024 * 1024, false, 2);

            assertTrue(first.validationReport().passed());
            assertTrue(retry.validationReport().passed());
            assertEquals(2L, coll.countDocuments());
            Document doc1 = coll.find(new Document("_id", 1L)).first();
            assertEquals(new Decimal128(new BigDecimal("42.99")), doc1.get("amount"));
            assertTrue(!doc1.containsKey("secret"));
        }
    }
}
