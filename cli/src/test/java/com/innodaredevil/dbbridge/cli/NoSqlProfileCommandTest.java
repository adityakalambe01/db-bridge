package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class NoSqlProfileCommandTest {
    @TempDir
    Path tempDir;

    @Test
    void profilesJsonDocumentsAndFlagsSampleLimit() throws Exception {
        Path docsFile = tempDir.resolve("docs.json");
        Files.writeString(docsFile, "[{\"_id\":\"1\",\"x\":1},{\"_id\":\"2\",\"x\":\"two\"}]");

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try {
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
            int exit = new CommandLine(new DbBridgeCommand())
                .execute("nosql-profile", "--file", docsFile.toString(), "--max-docs", "1");
            assertEquals(0, exit);
        } finally {
            System.setOut(previous);
        }
        String out = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(out.contains("\"approximate\" : true"));
        assertTrue(out.contains("Sample limit (1) reached"));
    }
}
