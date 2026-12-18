package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.DriverManager;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class DbBridgeCommandTest {
    @TempDir
    private Path tempDir;

    @Test
    void executesTheTopLevelCommand() {
        assertEquals(0, new CommandLine(new DbBridgeCommand()).execute());
    }

    @Test
    void testsConnectionAndInspectsLiveSqliteSchema() throws Exception {
        Path database = tempDir.resolve("cli-discovery.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE cli_customers (id INTEGER PRIMARY KEY)");
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            CommandLine cli = new CommandLine(new DbBridgeCommand());
            assertEquals(0, cli.execute(
                "connection-test", "--id", "sqlite", "--uri", "sqlite:" + database));
            assertTrue(output.toString(StandardCharsets.UTF_8)
                .contains("Connection test succeeded: sqlite"));

            output.reset();
            assertEquals(0, cli.execute(
                "schema-inspect", "--id", "sqlite", "--uri", "sqlite:" + database));
            assertTrue(output.toString(StandardCharsets.UTF_8).contains("cli_customers"));
        } finally {
            System.setOut(originalOut);
        }
    }

    @Test
    void rejectsSecretBearingUriWithoutEchoingTheSecret() {
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        CommandLine cli = commandLine(new ByteArrayOutputStream(), error);
        int exitCode = cli.execute(
            "connection-test", "--id", "sqlite", "--uri",
            "sqlite:/tmp/dbbridge-test.db?password=secret-value");

        assertFalse(exitCode == 0);
        assertFalse(error.toString().contains("secret-value"));
    }

    private CommandLine commandLine(ByteArrayOutputStream output,
                                    ByteArrayOutputStream error) {
        CommandLine cli = new CommandLine(new DbBridgeCommand());
        cli.setOut(new PrintWriter(output, true));
        cli.setErr(new PrintWriter(error, true));
        return cli;
    }
}
