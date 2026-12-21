package com.innodaredevil.dbbridge.engine.sql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.FieldMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.IdStrategy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteToDocumentPipelineTest {
    @TempDir
    Path tempDir;

    @Test
    void streamsRealSqliteRowsThroughDryRunAndBoundedDocumentWriter() throws Exception {
        Path dbFile = tempDir.resolve("source.db");
        String url = "jdbc:sqlite:" + dbFile.toAbsolutePath();
        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE orders (id INTEGER PRIMARY KEY, customer TEXT, total TEXT, secret TEXT)");
            try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO orders (id, customer, total, secret) VALUES (?, ?, ?, ?)")) {
                for (int i = 1; i <= 5; i++) {
                    ins.setInt(1, i);
                    ins.setString(2, "cust-" + i);
                    ins.setString(3, "10.50");
                    ins.setString(4, "internal-" + i);
                    ins.addBatch();
                }
                ins.executeBatch();
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(url);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, customer, total, secret FROM orders ORDER BY id")) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getLong("id"));
                row.put("customer", rs.getString("customer"));
                row.put("total", new BigDecimal(rs.getString("total")));
                row.put("secret", rs.getString("secret"));
                rows.add(row);
            }
        }

        TableMapping mapping = new TableMapping(
            "", "orders", "orders", List.of("id"), IdStrategy.SCALAR_KEY, true,
            List.of(
                new FieldMapping("customer", "customer.name", true, null, null),
                new FieldMapping("total", "amount", true, null, null),
                new FieldMapping("secret", null, false, null, null)),
            Map.of());

        Map<Object, Document> sink = new LinkedHashMap<>();
        SqlToDocumentExecutor.DocumentBatchWriter writer = (coll, docs) -> {
            docs.forEach(d -> sink.put(d.get("_id"), d));
            return new BulkWriteOutcome(docs.size(), docs.size(), 0, 0, 0, List.of());
        };

        var dryRun = SqlToDocumentExecutor.executeTable(
            "sqlite", "mongodb", mapping, rows, writer, 2, 1024 * 1024, true, 2);
        assertTrue(dryRun.dryRun());
        assertEquals(0, sink.size());
        assertEquals(2, dryRun.previewSample().size());

        var live = SqlToDocumentExecutor.executeTable(
            "sqlite", "mongodb", mapping, rows, writer, 2, 1024 * 1024, false, 2);
        assertTrue(live.validationReport().passed());
        assertEquals(5, sink.size());
        assertEquals(List.of("secret"), live.excludedColumns());
        assertFalse(sink.get(1L).containsKey("secret"));
    }
}
