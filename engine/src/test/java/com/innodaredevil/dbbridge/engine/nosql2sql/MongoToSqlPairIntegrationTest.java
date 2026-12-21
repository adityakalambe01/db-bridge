package com.innodaredevil.dbbridge.engine.nosql2sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.nosql2sql.NormalizationPlanner.Strategy;
import com.innodaredevil.dbbridge.engine.nosql2sql.ShapeEvolutionGuard.UnknownFieldPolicy;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Container-backed MongoDB -> PostgreSQL, MySQL, and SQLite integration suite.
 */
@Testcontainers(disabledWithoutDocker = true)
class MongoToSqlPairIntegrationTest {
    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    @TempDir
    Path tempDir;

    @Test
    void migratesMongoDocumentsToPostgresMysqlAndSqlite() throws Exception {
        ObjectId oid1 = new ObjectId();
        ObjectId oid2 = new ObjectId();
        try (MongoClient client = MongoClients.create(MONGO.getReplicaSetUrl())) {
            MongoCollection<Document> coll = client.getDatabase("src_db").getCollection("items");
            coll.insertMany(List.of(
                new Document("_id", oid1).append("name", "alpha").append("price", new Decimal128(new BigDecimal("19.99"))),
                new Document("_id", oid2).append("name", "beta").append("price", new Decimal128(new BigDecimal("5.00")))
                    .append("extra_field", "drift-value")));

            List<Document> docs = coll.find().into(new ArrayList<>());
            DocumentShapeProfile profile = DocumentShapeProfiler.profile(
                "mongodb", "src_db", "items",
                List.of(Map.of("_id", oid1, "name", "alpha", "price", new Decimal128(new BigDecimal("19.99")))),
                100);

            // PostgreSQL target (overflow JSON policy)
            var pgPlan = NormalizationPlanner.plan(profile, "public", "items", Strategy.JSON_COLUMN, true);
            try (Connection pg = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                 Statement s = pg.createStatement()) {
                s.execute("CREATE TABLE public.items (\"source_id\" VARCHAR(64) PRIMARY KEY, \"name\" TEXT, \"price\" NUMERIC(12,2), \"overflow_json\" TEXT)");
                var out = DocumentToSqlLoader.load(
                    pg, "postgresql", profile, pgPlan.tables().get(0), docs,
                    UnknownFieldPolicy.JSON_OVERFLOW_COLUMN, 10);
                assertEquals(2L, out.rowsInserted());
                try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM public.items WHERE overflow_json IS NOT NULL")) {
                    assertTrue(rs.next());
                    assertEquals(1, rs.getInt(1));
                }
            }

            // MySQL target (quarantine unseen field policy)
            var mysqlPlan = NormalizationPlanner.plan(profile, MYSQL.getDatabaseName(), "items", Strategy.JSON_COLUMN, true);
            try (Connection my = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
                 Statement s = my.createStatement()) {
                s.execute("CREATE TABLE items (`source_id` VARCHAR(64) PRIMARY KEY, `name` TEXT, `price` DECIMAL(12,2), `overflow_json` TEXT)");
                var out = DocumentToSqlLoader.load(
                    my, "mysql", profile, mysqlPlan.tables().get(0), docs,
                    UnknownFieldPolicy.QUARANTINE_RECORD, 10);
                assertEquals(1L, out.rowsInserted());
                assertEquals(1L, out.quarantined());
                assertNotNull(out.quarantineReasons().get(0));
            }

            // SQLite target (overflow JSON policy)
            Path sqlitePath = tempDir.resolve("target.db");
            var sqlitePlan = NormalizationPlanner.plan(profile, "", "items", Strategy.JSON_COLUMN, true);
            try (Connection sq = DriverManager.getConnection("jdbc:sqlite:" + sqlitePath.toAbsolutePath());
                 Statement s = sq.createStatement()) {
                s.execute("CREATE TABLE \"items\" (\"source_id\" TEXT PRIMARY KEY, \"name\" TEXT, \"price\" REAL, \"overflow_json\" TEXT)");
                var out = DocumentToSqlLoader.load(
                    sq, "sqlite", profile, sqlitePlan.tables().get(0), docs,
                    UnknownFieldPolicy.JSON_OVERFLOW_COLUMN, 10);
                assertEquals(2L, out.rowsInserted());
            }
        }
    }
}
