package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class PairMatrixCommandTest {
    @Test
    void defaultsToSupportedPairsOnlyAndSupportsAllFlag() {
        String supportedOnly = runCommand("pair-matrix");
        assertTrue(supportedOnly.contains("postgresql -> mysql"));
        assertTrue(supportedOnly.contains("mongodb -> redis"));
        assertFalse(supportedOnly.contains("PENDING_INTEGRATION"));

        String allPairs = runCommand("pair-matrix", "--all");
        assertTrue(allPairs.contains("PENDING_INTEGRATION"));

        String jsonOutput = runCommand("pair-matrix", "--json", "--direction", "NOSQL_TO_NOSQL");
        assertTrue(jsonOutput.startsWith("["));
        assertTrue(jsonOutput.contains("\"sourceId\":\"mongodb\""));
        assertTrue(jsonOutput.contains("\"supported\":true"));
    }

    private static String runCommand(String... args) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try {
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
            int exitCode = new CommandLine(new DbBridgeCommand()).execute(args);
            assertEquals(0, exitCode);
        } finally {
            System.setOut(previous);
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }
}
