package com.innodaredevil.dbbridge.engine.sql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.DuplicatePolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.FieldMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.IdStrategy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import java.math.BigDecimal;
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
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Container-backed PostgreSQL -> MongoDB integration fixture.
 * Skipped automatically when Docker is unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgreSqlToMongoDbIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    @Test
    void migratesPostgreSqlRowsToMongoAndSupportsIdempotentRetry() throws Exception {
        try (Connection conn = DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE orders (id BIGINT PRIMARY KEY, total NUMERIC(10,2), secret TEXT)");
            stmt.execute("INSERT INTO orders VALUES (1, 99.95, 'pg-secret'), (2, 12.34, 'pg-secret-2')");
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, total, secret FROM orders ORDER BY id")) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("total", rs.getBigDecimal("total"));
                row.put("secret", rs.getString("secret"));
                rows.add(row);
            }
        }

        TableMapping mapping = new TableMapping(
            "public", "orders", "orders", List.of("id"), IdStrategy.SCALAR_KEY, true,
            List.of(
                new FieldMapping("total", "amount", true, null, null),
                new FieldMapping("secret", null, false, null, null)),
            Map.of());

        try (MongoClient client = MongoClients.create(MONGO.getReplicaSetUrl())) {
            MongoCollection<Document> coll = client.getDatabase("dbbridge_pg_test").getCollection("orders");
            SqlToDocumentExecutor.DocumentBatchWriter writer = (name, batch) ->
                MongoBulkDocumentWriter.write(coll, batch, DuplicatePolicy.UPSERT, false);

            var first = SqlToDocumentExecutor.executeTable(
                "postgresql", "mongodb", mapping, rows, writer, 10, 1024 * 1024, false, 2);
            var retry = SqlToDocumentExecutor.executeTable(
                "postgresql", "mongodb", mapping, rows, writer, 10, 1024 * 1024, false, 2);

            assertTrue(first.validationReport().passed());
            assertTrue(retry.validationReport().passed());
            assertEquals(2L, coll.countDocuments());
            Document doc1 = coll.find(new Document("_id", 1L)).first();
            assertEquals(new Decimal128(new BigDecimal("99.95")), doc1.get("amount"));
            assertFalse(doc1.containsKey("secret"));
        }
    }
}
