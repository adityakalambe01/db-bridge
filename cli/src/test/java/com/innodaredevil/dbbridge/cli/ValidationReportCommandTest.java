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

class ValidationReportCommandTest {
    @TempDir
    Path tempDir;

    @Test
    void rendersReportAsEscapedCsv() throws Exception {
        Path reportFile = tempDir.resolve("report.json");
        Files.writeString(reportFile, """
            {"level":"KEYS_AND_COUNTS","sourceProvider":"sqlite","targetProvider":"mongodb",
             "dryRun":false,"passed":true,"sourceRowCount":5,"targetDocCount":5,
             "missingKeys":0,"missingReferences":0,"failedDocs":0,
             "excludedFields":["secret"],"unsupportedConstraints":[],"warnings":["=warn"]}
            """);

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try {
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
            int exit = new CommandLine(new DbBridgeCommand())
                .execute("validation-report", "--file", reportFile.toString(), "--format", "csv");
            assertEquals(0, exit);
        } finally {
            System.setOut(previous);
        }
        String csv = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(csv.contains("KEYS_AND_COUNTS,sqlite,mongodb"));
        assertTrue(csv.contains("'=warn"));
    }
}
