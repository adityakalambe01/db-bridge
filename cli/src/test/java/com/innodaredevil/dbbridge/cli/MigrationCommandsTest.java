package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import com.innodaredevil.dbbridge.engine.schema.NamespaceDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.SchemaJsonCodec;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.PrimaryKey;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class MigrationCommandsTest {
    @TempDir
    Path tempDir;

    @Test
    void validatesAndPreviewsSchemaJson() throws Exception {
        RelationalSchema schema = new RelationalSchema(
            1, "postgresql", "16", "app",
            List.of(new NamespaceDefinition("public", List.of(
                new TableDefinition("public", "users",
                    List.of(
                        ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                        ColumnDefinition.simple("created_at", ColumnType.of(LogicalType.TIMESTAMPTZ, "timestamptz"), false, 2)),
                    new PrimaryKey("pk_users", List.of("id")),
                    List.of(), List.of(), List.of(), null, Map.of())),
                Map.of())),
            List.of(), Map.of());
        Path file = tempDir.resolve("schema.json");
        Files.writeString(file, SchemaJsonCodec.toJson(schema));

        CommandLine cli = new CommandLine(new DbBridgeCommand());
        assertEquals(0, cli.execute("migration", "validate", "--schema", file.toString()));
        // Strict preview fails on lossy TIMESTAMPTZ -> MySQL DATETIME(6)
        assertNotEquals(0, cli.execute("migration", "preview",
            "--schema", file.toString(), "--target", "mysql"));
        // Explicit confirmation succeeds
        assertEquals(0, cli.execute("migration", "preview",
            "--schema", file.toString(), "--target", "mysql", "--allow-lossy"));
        // Reject invalid UUIDs before making API calls
        assertNotEquals(0, cli.execute("migration", "status",
            "--api", "http://localhost:8080", "--job", "not-a-uuid"));
        assertNotEquals(0, cli.execute("migration", "run",
            "--api", "http://localhost:8080", "--definition", "bad\"id"));
    }
}
