package com.innodaredevil.dbbridge.engine.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BatchLimit;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BoundedReader;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BoundedWriter;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.EntityMigrationResult;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.Status;
import com.innodaredevil.dbbridge.engine.validation.MigrationValidationReport;
import com.innodaredevil.dbbridge.engine.validation.MigrationValidationReport.EntityCheck;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Shared fixture, JDBC helpers, and assertion runner for all six directed
 * PostgreSQL/MySQL/SQLite pair integration tests.
 */
final class SqlPairTestSupport {
    static final List<String> COLUMNS = List.of("id", "name", "note");
    static final String TABLE = "pair_items";

    private SqlPairTestSupport() {
    }

    static ConnectorConfig sqliteConfig(Path path) {
        return new ConnectorConfig(
            "sqlite",
            Map.of("path", path.toAbsolutePath().toString(), "readOnly", "false", "busyTimeoutMs", "200"),
            new ConnectorConfig.SecretReference("sqlite-no-secret"),
            Duration.ofSeconds(5));
    }

    static ConnectorConfig postgresConfig(String host, int port, String db, String user) {
        return new ConnectorConfig(
            "postgresql",
            Map.of("host", host, "port", Integer.toString(port), "database", db,
                "username", user, "ssl", "false", "sslmode", "disable"),
            new ConnectorConfig.SecretReference("pg-secret"),
            Duration.ofSeconds(5));
    }

    static ConnectorConfig mySqlConfig(String host, int port, String db, String user) {
        return new ConnectorConfig(
            "mysql",
            Map.of("host", host, "port", Integer.toString(port), "database", db,
                "username", user, "sslMode", "DISABLED"),
            new ConnectorConfig.SecretReference("mysql-secret"),
            Duration.ofSeconds(5));
    }

    static void recreateTable(String jdbcUrl, String user, String pass, boolean seed) throws SQLException {
        try (Connection conn = open(jdbcUrl, user, pass); Statement stmt = conn.createStatement()) {
            stmt.execute("DROP TABLE IF EXISTS " + TABLE);
            stmt.execute("CREATE TABLE " + TABLE
                + " (id INTEGER PRIMARY KEY, name VARCHAR(100) NOT NULL, note TEXT)");
            if (seed) {
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO " + TABLE + " (id, name, note) VALUES (?, ?, ?)")) {
                    for (int i = 1; i <= 5; i++) {
                        ps.setInt(1, i);
                        ps.setString(2, "item-" + i);
                        if (i % 2 == 0) {
                            ps.setNull(3, java.sql.Types.VARCHAR);
                        } else {
                            ps.setString(3, "note-" + i);
                        }
                        ps.executeUpdate();
                    }
                }
            }
        }
    }

    static long countRows(String jdbcUrl, String user, String pass) throws SQLException {
        try (Connection conn = open(jdbcUrl, user, pass);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + TABLE)) {
            return rs.next() ? rs.getLong(1) : 0L;
        }
    }

    static void runAndValidate(
        String sourceProvider,
        String targetProvider,
        BoundedReader<Map<String, Object>> reader,
        BoundedWriter<Map<String, Object>> writer,
        String targetJdbcUrl,
        String targetUser,
        String targetPass
    ) throws SQLException {
        StreamingTableExecutor executor = new StreamingTableExecutor(new CheckpointStore.InMemory());
        MigrationRunOptions options = new MigrationRunOptions(
            new BatchLimit(2, 65536), ConflictPolicy.FAIL, false, 1, List.of("id"));

        EntityMigrationResult result = executor.execute(
            TABLE, reader, writer, row -> row, options, new AtomicBoolean(false), null);

        assertEquals(Status.COMPLETED, result.status());
        assertEquals(5L, result.writtenRecords());

        long targetCount = countRows(targetJdbcUrl, targetUser, targetPass);
        EntityCheck check = EntityCheck.ofCounts(TABLE, 5L, targetCount);
        MigrationValidationReport report = new MigrationValidationReport(
            sourceProvider, targetProvider, false, check.matched(), List.of(check), List.of());
        assertTrue(report.passed());
    }

    private static Connection open(String jdbcUrl, String user, String pass) throws SQLException {
        return user == null
            ? DriverManager.getConnection(jdbcUrl)
            : DriverManager.getConnection(jdbcUrl, user, pass);
    }
}
