package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class NoSqlProfilesCommandTest {
    @Test
    void listsProfilesFilteredByPhaseAndFamily() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try {
            System.setOut(new PrintStream(out));
            int exit = new CommandLine(new DbBridgeCommand())
                .execute("nosql-profiles", "--phase", "VECTOR-BACKLOG", "--family", "VECTOR");
            assertEquals(0, exit);
        } finally {
            System.setOut(original);
        }
        String text = out.toString();
        assertTrue(text.contains("qdrant"));
        assertTrue(text.contains("milvus"));
    }
}
