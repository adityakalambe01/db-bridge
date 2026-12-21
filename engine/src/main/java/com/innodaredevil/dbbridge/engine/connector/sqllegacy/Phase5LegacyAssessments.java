package com.innodaredevil.dbbridge.engine.connector.sqllegacy;

import static com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.Disposition.BLOCKED_VENDOR_ACCESS;
import static com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.Disposition.CANDIDATE;
import static com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.Disposition.REQUIRES_API_SELECTION;
import static com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.MaintenanceStatus.ACTIVE_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.MaintenanceStatus.COMMERCIAL_VENDOR;
import static com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.MaintenanceStatus.LEGACY_SPECIALIZED;

import java.util.List;
import java.util.Optional;

/**
 * Authoritative assessments for all 11 SQL Phase 5 legacy and specialized databases.
 */
public final class Phase5LegacyAssessments {
    private static final List<LegacySqlAssessment> ALL = List.of(
        new LegacySqlAssessment("opentsdb", "OpenTSDB", LEGACY_SPECIALIZED, REQUIRES_API_SELECTION,
            "HTTP time-series export API (not general SQL)", "LGPL-2.1",
            "No general SQL interface", "Define bounded HTTP export profile under time-series track"),
        new LegacySqlAssessment("ingres", "Ingres", COMMERCIAL_VENDOR, BLOCKED_VENDOR_ACCESS,
            "JDBC (iijdbc)", "Commercial",
            "No public reproducible test image or driver", "Acquire vendor driver/container access"),
        new LegacySqlAssessment("maxdb", "SAP MaxDB", COMMERCIAL_VENDOR, BLOCKED_VENDOR_ACCESS,
            "JDBC (sapdbc)", "SAP License",
            "Licensing and vendor test access required", "Confirm SAP redistribution policy and test env"),
        new LegacySqlAssessment("actian-vector", "Actian Vector", COMMERCIAL_VENDOR, BLOCKED_VENDOR_ACCESS,
            "JDBC (iijdbc)", "Commercial",
            "Commercial driver and product access required", "Verify exact product version and driver"),
        new LegacySqlAssessment("raima", "Raima Database Manager", COMMERCIAL_VENDOR, BLOCKED_VENDOR_ACCESS,
            "Native SDK / rdm-jdbc", "Commercial",
            "Embedded commercial SDK required", "Evaluate runtime packaging and licensing"),
        new LegacySqlAssessment("actian-zen", "Actian Zen", COMMERCIAL_VENDOR, BLOCKED_VENDOR_ACCESS,
            "JDBC (zen-jdbc)", "Commercial",
            "Commercial driver and version access required", "Obtain vendor SDK for type/auth verification"),
        new LegacySqlAssessment("interbase", "InterBase", COMMERCIAL_VENDOR, BLOCKED_VENDOR_ACCESS,
            "JDBC (interclient)", "Commercial",
            "Commercial license; distinct from Firebird", "Test separately from Firebird with vendor access"),
        new LegacySqlAssessment("mimer", "Mimer SQL", COMMERCIAL_VENDOR, BLOCKED_VENDOR_ACCESS,
            "JDBC (mimer-jdbc)", "Commercial",
            "Commercial driver and test environment required", "Verify catalog and types on vendor instance"),
        new LegacySqlAssessment("virtuoso", "Virtuoso", ACTIVE_OPEN_SOURCE, REQUIRES_API_SELECTION,
            "Multi-model SQL / RDF / Graph (virtjdbc)", "GPL/Commercial",
            "SQL, RDF, and graph APIs must be separated", "Publish separate profile per API before testing"),
        new LegacySqlAssessment("ignite", "Apache Ignite", ACTIVE_OPEN_SOURCE, CANDIDATE,
            "SQL tables separated from KV/cache API (ignite-jdbc)", "Apache-2.0",
            "Persistence mode and cache vs SQL split required", "Add Docker contract suite with explicit persistence"),
        new LegacySqlAssessment("foundationdb", "FoundationDB", ACTIVE_OPEN_SOURCE, REQUIRES_API_SELECTION,
            "Ordered KV foundation (fdb-java)", "Apache-2.0",
            "Raw KV alone is not SQL support", "Select a concrete record layer before enabling SQL profile")
    );

    private Phase5LegacyAssessments() {}

    public static List<LegacySqlAssessment> all() {
        return ALL;
    }

    public static Optional<LegacySqlAssessment> findById(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        return ALL.stream().filter(a -> a.id().equalsIgnoreCase(id)).findFirst();
    }
}
