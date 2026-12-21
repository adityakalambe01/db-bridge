package com.innodaredevil.dbbridge.cli;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.engine.nosql2sql.DocumentShapeProfile;
import com.innodaredevil.dbbridge.engine.nosql2sql.DocumentShapeProfiler;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "nosql-profile",
    description = "Profile heterogeneous JSON documents and print machine-readable warnings"
)
public class NoSqlProfileCommand implements Runnable {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Option(names = "--file", required = true, description = "Path to JSON array of sample documents")
    Path file;

    @Option(names = "--collection", defaultValue = "collection", description = "Logical collection name")
    String collection;

    @Option(names = "--max-docs", defaultValue = "1000", description = "Maximum documents to scan")
    int maxDocs;

    @Override
    public void run() {
        try {
            List<Map<String, Object>> docs = MAPPER.readValue(
                Files.readString(file), new TypeReference<>() {});
            DocumentShapeProfile profile = DocumentShapeProfiler.profile(
                "json-sample", "", collection, docs, maxDocs);
            System.out.println(MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(profile));
        } catch (IOException | RuntimeException error) {
            throw new CommandLine.ExecutionException(
                new CommandLine(this), "Failed to profile documents: " + error.getMessage());
        }
    }
}
