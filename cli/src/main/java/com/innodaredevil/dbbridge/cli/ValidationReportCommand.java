package com.innodaredevil.dbbridge.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentValidationReport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "validation-report",
    description = "Display or export a SQL-to-NoSQL validation report as JSON or CSV"
)
public class ValidationReportCommand implements Runnable {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Option(names = "--file", required = true, description = "Path to validation report JSON")
    Path file;

    @Option(names = "--format", defaultValue = "json", description = "Output format: json or csv")
    String format;

    @Option(names = "--max-chars", defaultValue = "262144", description = "Maximum CSV output length")
    int maxChars;

    @Override
    public void run() {
        try {
            DocumentValidationReport report = MAPPER.readValue(
                Files.readString(file), DocumentValidationReport.class);
            if ("csv".equalsIgnoreCase(format)) {
                System.out.print(report.toBoundedCsv(maxChars));
            } else {
                System.out.println(MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(report));
            }
        } catch (IOException | RuntimeException error) {
            throw new CommandLine.ExecutionException(
                new CommandLine(this), "Failed to render validation report: " + error.getMessage());
        }
    }
}
