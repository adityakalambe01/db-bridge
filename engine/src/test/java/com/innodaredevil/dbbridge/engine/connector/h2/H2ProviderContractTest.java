package com.innodaredevil.dbbridge.engine.connector.h2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class H2ProviderContractTest {
    private final H2Connector connector = new H2Connector();

    @Test
    void satisfiesConnectionDiscoveryBoundedReadWriteContract() throws Exception {
        String dbName = "contract_" + UUID.randomUUID().toString().replace("-", "");
        var config = new ConnectorConfig(
            "h2",
            Map.of("mode", "mem", "path", dbName, "dbCloseDelaySeconds", "60"),
            null,
            Duration.ofSeconds(10));

        try (Connection conn = DriverManager.getConnection(
            "jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=60", "sa", "");
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE \"notes\" (\"id\" INT PRIMARY KEY, \"body\" VARCHAR(120))");
        }

        connector.testConnection(config);
        var discovery = connector.discover(config);
        assertTrue(discovery.tables().stream().anyMatch(t -> "notes".equals(t.name())));

        var limit = new ConnectorLifecycle.BatchLimit(10, 4096);
        try (var writer = connector.openWriter(config, "PUBLIC", "notes", List.of("id", "body"))) {
            writer.write(List.of(Map.of("id", 1, "body", "ok")), limit);
            writer.flush();
        }
        try (var reader = connector.openReader(config, "PUBLIC", "notes")) {
            var rows = reader.readBatch(limit);
            assertEquals(1, rows.size());
            assertEquals("ok", rows.get(0).get("body"));
        }
    }
}
