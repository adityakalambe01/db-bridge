package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.conversion.ConversionPolicy;
import com.innodaredevil.dbbridge.engine.conversion.TypeMappingRegistry;
import com.innodaredevil.dbbridge.engine.planning.DdlPlan;
import com.innodaredevil.dbbridge.engine.planning.TargetSchemaPlanner;
import com.innodaredevil.dbbridge.engine.planning.TargetSchemaPolicy;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.SchemaJsonCodec;
import com.innodaredevil.dbbridge.engine.schema.SchemaValidator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "migration",
    description = "SQL migration validate, preview, and lifecycle commands",
    subcommands = {
        MigrationCommands.ValidateCommand.class,
        MigrationCommands.PreviewCommand.class,
        MigrationCommands.RunCommand.class,
        MigrationCommands.StatusCommand.class,
        MigrationCommands.CancelCommand.class,
        MigrationCommands.ReportCommand.class
    }
)
public class MigrationCommands implements Runnable {
    @Override
    public void run() {
        CommandLine.usage(this, System.out);
    }

    @Command(name = "validate", description = "Validate a canonical schema JSON file")
    static class ValidateCommand implements Runnable {
        @Option(names = "--schema", required = true, description = "Path to canonical schema JSON")
        Path schemaPath;

        @Override
        public void run() {
            RelationalSchema schema = readSchema(this, schemaPath);
            List<String> errors = SchemaValidator.validate(schema);
            if (!errors.isEmpty()) {
                throw new CommandLine.ExecutionException(
                    new CommandLine(this), "Schema validation failed: " + String.join("; ", errors));
            }
            System.out.println("Schema valid: " + schema.databaseName()
                + " (" + schema.allTables().size() + " tables)");
        }
    }

    @Command(name = "preview", description = "Generate target DDL plan and warnings without writing")
    static class PreviewCommand implements Runnable {
        @Option(names = "--schema", required = true)
        Path schemaPath;
        @Option(names = "--target", required = true)
        String targetProvider;
        @Option(names = "--policy", defaultValue = "CREATE")
        TargetSchemaPolicy policy;
        @Option(names = "--allow-lossy", defaultValue = "false")
        boolean allowLossy;

        @Override
        public void run() {
            RelationalSchema schema = readSchema(this, schemaPath);
            ConversionPolicy conversionPolicy = new ConversionPolicy(
                ConversionPolicy.OverflowPolicy.FAIL,
                ConversionPolicy.TruncationPolicy.FAIL,
                ConversionPolicy.RoundingPolicy.HALF_UP,
                allowLossy,
                false);
            try {
                DdlPlan plan = new TargetSchemaPlanner(new TypeMappingRegistry())
                    .plan(schema, targetProvider, policy, false, conversionPolicy);
                System.out.println("Target: " + plan.targetProvider()
                    + " | Policy: " + plan.policy()
                    + " | Cycles: " + plan.hasCycles());
                plan.statements().forEach(stmt -> System.out.println(stmt.sql() + ";"));
                plan.warnings().forEach(w -> System.out.println("WARNING: " + w));
            } catch (RuntimeException error) {
                throw new CommandLine.ExecutionException(
                    new CommandLine(this), "Preview failed: " + error.getMessage());
            }
        }
    }

    @Command(name = "run", description = "Create and start a migration job via the API")
    static class RunCommand implements Runnable {
        @Option(names = "--api", required = true)
        String apiUrl;
        @Option(names = "--definition", required = true)
        String definitionId;
        @Option(names = "--dry-run", defaultValue = "false")
        boolean dryRun;
        @Option(names = "--total")
        Long totalRecords;

        @Override
        public void run() {
            String safeDefId = requireUuid(this, definitionId, "definition");
            String totalField = totalRecords == null ? "null" : totalRecords.toString();
            String body = "{\"definitionId\":\"" + safeDefId
                + "\",\"dryRun\":" + dryRun
                + ",\"totalRecords\":" + totalField + "}";
            System.out.println(MigrationApiHttp.post(apiUrl, "/api/v1/migrations/jobs", body));
        }
    }

    @Command(name = "status", description = "Fetch status and timing for a migration job")
    static class StatusCommand implements Runnable {
        @Option(names = "--api", required = true)
        String apiUrl;
        @Option(names = "--job", required = true)
        String jobId;

        @Override
        public void run() {
            String safeJobId = requireUuid(this, jobId, "job");
            System.out.println(MigrationApiHttp.get(apiUrl, "/api/v1/migrations/jobs/" + safeJobId));
            System.out.println(MigrationApiHttp.get(apiUrl, "/api/v1/migrations/jobs/" + safeJobId + "/timing"));
        }
    }

    @Command(name = "cancel", description = "Cancel a migration job via the API")
    static class CancelCommand implements Runnable {
        @Option(names = "--api", required = true)
        String apiUrl;
        @Option(names = "--job", required = true)
        String jobId;

        @Override
        public void run() {
            String safeJobId = requireUuid(this, jobId, "job");
            System.out.println(MigrationApiHttp.post(
                apiUrl, "/api/v1/migrations/jobs/" + safeJobId + "/cancel", "{}"));
        }
    }

    @Command(name = "report", description = "Fetch lifecycle events and timing report for a job")
    static class ReportCommand implements Runnable {
        @Option(names = "--api", required = true)
        String apiUrl;
        @Option(names = "--job", required = true)
        String jobId;

        @Override
        public void run() {
            String safeJobId = requireUuid(this, jobId, "job");
            System.out.println(MigrationApiHttp.get(apiUrl, "/api/v1/migrations/jobs/" + safeJobId));
            System.out.println(MigrationApiHttp.get(apiUrl, "/api/v1/migrations/jobs/" + safeJobId + "/events"));
            System.out.println(MigrationApiHttp.get(apiUrl, "/api/v1/migrations/jobs/" + safeJobId + "/timing"));
        }
    }

    private static String requireUuid(Object cmd, String raw, String field) {
        try {
            return UUID.fromString(raw).toString();
        } catch (IllegalArgumentException error) {
            throw new CommandLine.ExecutionException(
                new CommandLine(cmd), "Invalid " + field + " UUID");
        }
    }

    private static RelationalSchema readSchema(Object cmd, Path path) {
        try {
            return SchemaJsonCodec.fromJson(Files.readString(path));
        } catch (IOException | RuntimeException error) {
            throw new CommandLine.ExecutionException(
                new CommandLine(cmd), "Failed to read schema: " + error.getMessage());
        }
    }
}
