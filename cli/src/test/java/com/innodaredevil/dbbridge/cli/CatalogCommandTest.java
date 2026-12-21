package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CatalogCommandTest {
    @Test
    void printsFilteredCatalogEntries() {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try {
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
            int exitCode = new CommandLine(new DbBridgeCommand())
                .execute("catalog", "--phase", "VECTOR-BACKLOG");
            assertEquals(0, exitCode);
        } finally {
            System.setOut(previous);
        }
        String output = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("qdrant"));
        assertTrue(output.contains("milvus"));
    }
}
