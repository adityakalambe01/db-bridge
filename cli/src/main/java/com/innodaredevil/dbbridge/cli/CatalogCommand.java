package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus;
import com.innodaredevil.dbbridge.engine.catalog.ConnectorCatalog;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "catalog", description = "List SQL and NoSQL connector coverage catalog")
public class CatalogCommand implements Runnable {
    @Option(names = "--family", description = "Filter by ConnectorFamily")
    ConnectorFamily family;

    @Option(names = "--status", description = "Filter by SupportStatus")
    SupportStatus status;

    @Option(names = "--phase", description = "Filter by phase (e.g. SQL-P1, NOSQL-P2, VECTOR-BACKLOG)")
    String phase;

    @Override
    public void run() {
        ConnectorCatalog.all().stream()
            .filter(e -> family == null || e.family() == family)
            .filter(e -> status == null || e.status() == status)
            .filter(e -> phase == null || phase.isBlank() || e.phase().equalsIgnoreCase(phase))
            .forEach(e -> System.out.println(
                e.id() + "\t" + e.family() + "\t" + e.phase() + "\t" + e.status() + "\t" + e.displayName()));
    }
}
