package com.innodaredevil.dbbridge.engine.catalog;

import com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Authoritative, read-only catalog of SQL and NoSQL connectors and their honest
 * implementation status, driver/license notes, and verification requirements.
 */
public final class ConnectorCatalog {
    private static final List<CatalogEntry> ALL = buildAll();

    private ConnectorCatalog() {}

    public static List<CatalogEntry> all() {
        return ALL;
    }

    public static Optional<CatalogEntry> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(e -> e.id().equalsIgnoreCase(id)).findFirst();
    }

    public static List<CatalogEntry> byFamily(ConnectorFamily family) {
        return ALL.stream().filter(e -> e.family() == family).toList();
    }

    public static List<CatalogEntry> byStatus(SupportStatus status) {
        return ALL.stream().filter(e -> e.status() == status).toList();
    }

    public static List<CatalogEntry> byPhase(String phase) {
        return ALL.stream().filter(e -> e.phase().equalsIgnoreCase(phase)).toList();
    }

    private static List<CatalogEntry> buildAll() {
        List<CatalogEntry> combined = new ArrayList<>();
        combined.addAll(SqlCatalogEntries.entries());
        combined.addAll(NoSqlCatalogEntries.entries());
        return Collections.unmodifiableList(combined);
    }
}
