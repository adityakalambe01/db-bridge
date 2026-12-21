package com.innodaredevil.dbbridge.engine.catalog;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;

/**
 * Immutable catalog entry describing a database connector's track, phase,
 * honest support status, driver/license note, and rationale.
 */
public record CatalogEntry(
    String id,
    String displayName,
    ConnectorFamily family,
    Track track,
    String phase,
    SupportStatus status,
    String driverOrProtocol,
    String licenseNote,
    String rationale
) {
    public enum Track {
        SQL,
        NOSQL
    }

    public enum SupportStatus {
        IMPLEMENTED_CORE,
        PROVIDER_SCAFFOLD,
        CANDIDATE_PLANNED,
        REQUIRES_VENDOR_ENV,
        BLOCKED_LICENSE
    }

    public CatalogEntry {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("CatalogEntry id is required");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("CatalogEntry displayName is required");
        }
        if (family == null || track == null || status == null) {
            throw new IllegalArgumentException("family, track, and status are required for " + id);
        }
        if (rationale == null || rationale.isBlank()) {
            throw new IllegalArgumentException("rationale is required for " + id);
        }
    }
}
