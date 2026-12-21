package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class NoSqlPhase345CommandTest {
    @Test
    void printsGraphWideAndSearchSemantics() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try {
            System.setOut(new PrintStream(out));
            int exit = new CommandLine(new DbBridgeCommand()).execute("nosql-phase3-5");
            assertEquals(0, exit);
        } finally {
            System.setOut(original);
        }
        String text = out.toString();
        assertTrue(text.contains("neo4j"));
        assertTrue(text.contains("apache-ozone"));
        assertTrue(text.contains("elasticsearch"));
    }
}
