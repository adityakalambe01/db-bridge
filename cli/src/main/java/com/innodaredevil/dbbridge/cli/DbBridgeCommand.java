package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.EngineIdentity;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "dbbridge",
    description = "DB Bridge command-line client",
    mixinStandardHelpOptions = true,
    version = "dbbridge 0.1.0",
    subcommands = {
        DbBridgeCommand.VersionCommand.class,
        DbBridgeCommand.ConnectorsCommand.class,
        CatalogCommand.class,
        PairMatrixCommand.class,
        SqlProfilesCommand.class,
        NoSqlProfilesCommand.class,
        NoSqlPhase2Command.class,
        NoSqlPhase345Command.class,
        NoSqlPhase67Command.class,
        ValidationReportCommand.class,
        NoSqlProfileCommand.class,
        DbBridgeCommand.ConnectionTestCommand.class,
        DbBridgeCommand.SchemaInspectCommand.class,
        MigrationCommands.class
    }
)
public class DbBridgeCommand implements Runnable {
    @Override
    public void run() {
        System.out.println(EngineIdentity.moduleName());
    }

    public static void main(String[] args) {
        int code = new CommandLine(new DbBridgeCommand())
            .setExecutionExceptionHandler((ex, cmd, parseResult) -> {
                cmd.getErr().println(CliSecretRedactor.redact(ex.getMessage()));
                return CliExitCodes.INTERNAL_ERROR;
            })
            .execute(args);
        System.exit(code);
    }

    @Command(name = "version", description = "Print CLI version and module identity")
    static class VersionCommand implements Runnable {
        @Option(names = "--json", description = "Emit JSON output")
        boolean json;

        @Override
        public void run() {
            if (json) {
                System.out.println("{\"name\":\"dbbridge\",\"version\":\"0.1.0\",\"engine\":\""
                    + EngineIdentity.moduleName() + "\"}");
                return;
            }
            System.out.println("dbbridge 0.1.0 (" + EngineIdentity.moduleName() + ")");
        }
    }

    @Command(name = "connectors", description = "List registered connectors")
    static class ConnectorsCommand implements Runnable {
        @Option(names = "--json", description = "Emit JSON output")
        boolean json;

        @Override
        public void run() {
            var all = com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry.load().all();
            if (json) {
                StringBuilder out = new StringBuilder("[");
                for (int i = 0; i < all.size(); i++) {
                    var meta = all.get(i).metadata();
                    if (i > 0) out.append(',');
                    out.append("{\"id\":\"").append(meta.id())
                        .append("\",\"displayName\":\"").append(meta.displayName()).append("\"}");
                }
                out.append(']');
                System.out.println(out);
                return;
            }
            all.forEach(registration -> System.out.println(
                registration.metadata().id() + " "
                    + registration.metadata().displayName()));
        }
    }

    @Command(name = "connection-test", description = "Test a connector configuration")
    static class ConnectionTestCommand implements Runnable {
        @Option(names = "--id", required = true)
        String connectorId;
        @Option(names = "--uri")
        String uri;
        @Option(names = "--secret")
        String secretReference;

        @Override
        public void run() {
            try {
                var config = uri == null
                    ? new com.innodaredevil.dbbridge.engine.connector.ConnectorConfig(
                        connectorId, java.util.Map.of(), secretReference == null ? null
                            : new com.innodaredevil.dbbridge.engine.connector.ConnectorConfig.SecretReference(secretReference),
                        java.time.Duration.ofSeconds(10))
                    : com.innodaredevil.dbbridge.engine.connector.ConnectionConfigNormalizer
                        .fromUri(uri, secretReference, java.time.Duration.ofSeconds(10));
                if (!config.connectorId().equals(connectorId)) {
                    throw new IllegalArgumentException(
                        "URI connector does not match --id");
                }
                new com.innodaredevil.dbbridge.engine.connector.ConnectorDiscoveryService(
                    com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry.load())
                    .testConnection(config);
                System.out.println("Connection test succeeded: " + config.connectorId());
            } catch (RuntimeException error) {
                throw new CommandLine.ExecutionException(
                    new CommandLine(this),
                    "Connection test failed: " + CliSecretRedactor.redact(error.getMessage()));
            }
        }
    }

    @Command(name = "schema-inspect", description = "Discover a schema")
    static class SchemaInspectCommand implements Runnable {
        @Option(names = "--id", required = true)
        String connectorId;
        @Option(names = "--uri", required = true)
        String uri;
        @Option(names = "--secret")
        String secretReference;

        @Override
        public void run() {
            var config = com.innodaredevil.dbbridge.engine.connector.ConnectionConfigNormalizer
                .fromUri(uri, secretReference, java.time.Duration.ofSeconds(10));
            if (!config.connectorId().equals(connectorId)) {
                throw new IllegalArgumentException(
                    "URI connector does not match --id");
            }
            Object discovery = new com.innodaredevil.dbbridge.engine.connector.ConnectorDiscoveryService(
                com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry.load())
                .discover(config);
            System.out.println(discovery);
        }
    }
}
