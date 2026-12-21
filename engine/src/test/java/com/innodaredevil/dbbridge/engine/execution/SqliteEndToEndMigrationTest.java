package com.innodaredevil.dbbridge.engine.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle.BatchLimit;
import com.innodaredevil.dbbridge.engine.connector.sqlite.SqliteConnector;
import com.innodaredevil.dbbridge.engine.conversion.ConversionPolicy;
import com.innodaredevil.dbbridge.engine.conversion.TypeMappingRegistry;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.EntityMigrationResult;
import com.innodaredevil.dbbridge.engine.execution.BatchExecutionResult.Status;
import com.innodaredevil.dbbridge.engine.planning.DdlPlan;
import com.innodaredevil.dbbridge.engine.planning.TargetSchemaPlanner;
import com.innodaredevil.dbbridge.engine.planning.TargetSchemaPolicy;
import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import com.innodaredevil.dbbridge.engine.schema.NamespaceDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.PrimaryKey;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import com.innodaredevil.dbbridge.engine.validation.MigrationValidationReport;
import com.innodaredevil.dbbridge.engine.validation.MigrationValidationReport.EntityCheck;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteEndToEndMigrationTest {
    @TempDir
    Path tempDir;

    @Test
    void migratesAndValidatesRealSqliteTablesWithDryRunSafety() throws Exception {
        Path sourceFile = tempDir.resolve("source.db");
        Path targetFile = tempDir.resolve("target.db");
        seedSource(sourceFile);

        RelationalSchema schema = new RelationalSchema(
            1, "sqlite", "3.47", "source",
            List.of(new NamespaceDefinition("main", List.of(
                new TableDefinition("main", "users",
                    List.of(
                        ColumnDefinition.simple("id", ColumnType.of(LogicalType.INTEGER, "INTEGER"), false, 1),
                        ColumnDefinition.simple("name", ColumnType.of(LogicalType.TEXT, "TEXT"), false, 2),
                        ColumnDefinition.simple("note", ColumnType.of(LogicalType.TEXT, "TEXT"), true, 3)),
                    new PrimaryKey("pk_users", List.of("id")),
                    List.of(), List.of(), List.of(), null, Map.of())),
                Map.of())),
            List.of(), Map.of());

        TargetSchemaPlanner planner = new TargetSchemaPlanner(new TypeMappingRegistry());
        ConversionPolicy policy = new ConversionPolicy(
            ConversionPolicy.OverflowPolicy.FAIL,
            ConversionPolicy.TruncationPolicy.FAIL,
            ConversionPolicy.RoundingPolicy.HALF_UP,
            true, false);
        DdlPlan plan = planner.plan(schema, "sqlite", TargetSchemaPolicy.CREATE, false, policy);
        try (Connection targetConn = DriverManager.getConnection("jdbc:sqlite:" + targetFile);
             Statement stmt = targetConn.createStatement()) {
            for (DdlPlan.DdlStatement ddl : plan.statements()) {
                stmt.execute(ddl.sql());
            }
        }

        SqliteConnector connector = new SqliteConnector();
        ConnectorConfig srcConfig = configFor(sourceFile);
        ConnectorConfig tgtConfig = configFor(targetFile);
        StreamingTableExecutor executor = new StreamingTableExecutor(new CheckpointStore.InMemory());

        // Dry run must leave target empty
        MigrationRunOptions dryOptions = new MigrationRunOptions(
            new BatchLimit(2, 65536), ConflictPolicy.FAIL, true, 1, List.of("id"));
        EntityMigrationResult dryResult = executor.execute(
            "main.users",
            connector.openReader(srcConfig, "main", "users"),
            null, row -> row, dryOptions, new AtomicBoolean(false), null);
        assertEquals(Status.DRY_RUN, dryResult.status());
        assertEquals(5, dryResult.processedRecords());
        assertEquals(0L, countRows(targetFile, "users"));

        // Actual streaming migration
        MigrationRunOptions runOptions = new MigrationRunOptions(
            new BatchLimit(2, 65536), ConflictPolicy.FAIL, false, 1, List.of("id"));
        EntityMigrationResult runResult = executor.execute(
            "main.users",
            connector.openReader(srcConfig, "main", "users"),
            connector.openWriter(tgtConfig, "main", "users", List.of("id", "name", "note")),
            row -> row, runOptions, new AtomicBoolean(false), null);
        assertEquals(Status.COMPLETED, runResult.status());
        assertEquals(5L, runResult.writtenRecords());

        long sourceCount = countRows(sourceFile, "users");
        long targetCount = countRows(targetFile, "users");
        EntityCheck check = EntityCheck.ofCounts("main.users", sourceCount, targetCount);
        MigrationValidationReport report = new MigrationValidationReport(
            "sqlite", "sqlite", false, check.matched(), List.of(check), plan.warnings());
        assertTrue(report.passed());
        assertEquals(5L, targetCount);
    }

    private static void seedSource(Path dbPath) throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE users (id INTEGER PRIMARY KEY, name TEXT NOT NULL, note TEXT)");
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO users (id, name, note) VALUES (?, ?, ?)")) {
                for (int i = 1; i <= 5; i++) {
                    ps.setInt(1, i);
                    ps.setString(2, "user-" + i);
                    if (i % 2 == 0) ps.setNull(3, java.sql.Types.VARCHAR);
                    else ps.setString(3, "note-" + i);
                    ps.executeUpdate();
                }
            }
        }
    }

    private static long countRows(Path dbPath, String table) throws Exception {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : 0L;
        }
    }

    private static ConnectorConfig configFor(Path dbPath) {
        return new ConnectorConfig(
            "sqlite",
            Map.of(
                "path", dbPath.toAbsolutePath().toString(),
                "readOnly", "false",
                "busyTimeoutMs", "100"),
            new ConnectorConfig.SecretReference("sqlite-no-secret"),
            Duration.ofSeconds(2));
    }
}
