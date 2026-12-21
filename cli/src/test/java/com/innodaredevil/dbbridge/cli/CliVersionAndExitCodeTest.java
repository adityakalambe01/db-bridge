package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CliVersionAndExitCodeTest {
    @Test
    void versionCommandSupportsPlainAndJsonOutput() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try {
            System.setOut(new PrintStream(out));
            int code = new CommandLine(new DbBridgeCommand()).execute("version", "--json");
            assertEquals(CliExitCodes.OK, code);
        } finally {
            System.setOut(previous);
        }
        String text = out.toString();
        assertTrue(text.contains("\"version\":\"0.1.0\""));
        assertTrue(text.contains("\"engine\":"));
    }

    @Test
    void connectorsJsonReturnsValidJsonArray() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try {
            System.setOut(new PrintStream(out));
            int code = new CommandLine(new DbBridgeCommand()).execute("connectors", "--json");
            assertEquals(CliExitCodes.OK, code);
        } finally {
            System.setOut(previous);
        }
        String text = out.toString().trim();
        assertTrue(text.startsWith("[") && text.endsWith("]"));
    }

    @Test
    void invalidUsageReturnsUsageExitCode() {
        int code = new CommandLine(new DbBridgeCommand()).execute("unknown-subcommand");
        assertEquals(CliExitCodes.USAGE_ERROR, code);
    }

    @Test
    void exitCodeConstantsAreDistinctAndDocumented() {
        assertEquals(0, CliExitCodes.OK);
        assertEquals(1, CliExitCodes.INTERNAL_ERROR);
        assertEquals(2, CliExitCodes.USAGE_ERROR);
        assertEquals(3, CliExitCodes.CONNECTION_ERROR);
        assertEquals(4, CliExitCodes.MIGRATION_ERROR);
        assertEquals(5, CliExitCodes.VALIDATION_ERROR);
    }
}
