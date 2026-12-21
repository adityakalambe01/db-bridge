package com.innodaredevil.dbbridge.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class SqlProfilesCommandTest {
    @Test
    void printsFilteredProfilesWithCaveats() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try {
            System.setOut(new PrintStream(out));
            int exit = new CommandLine(new SqlProfilesCommand()).execute("--phase", "SQL-P2");
            assertEquals(0, exit);
        } finally {
            System.setOut(previous);
        }
        String text = out.toString();
        assertTrue(text.contains("cockroachdb"));
        assertTrue(text.contains("ddl=false"));
    }
}
