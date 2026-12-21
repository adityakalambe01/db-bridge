package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class NoSqlPhase2CommandTest {
    @Test
    void printsDocumentAndKeyValueSemantics() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try {
            System.setOut(new PrintStream(out));
            int exit = new CommandLine(new DbBridgeCommand()).execute("nosql-phase2");
            assertEquals(0, exit);
        } finally {
            System.setOut(original);
        }
        String text = out.toString();
        assertTrue(text.contains("arangodb-doc"));
        assertTrue(text.contains("ravendb"));
        assertTrue(text.contains("scylladb-kv"));
        assertTrue(text.contains("berkeleydb"));
    }
}
