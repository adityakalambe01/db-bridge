package com.innodaredevil.dbbridge.engine.connector.sqllegacy;

/**
 * Structured intake and lifecycle assessment for SQL Phase 5 legacy and
 * specialized candidates.
 */
public record LegacySqlAssessment(
    String id,
    String displayName,
    MaintenanceStatus maintenance,
    Disposition disposition,
    String apiScope,
    String licenseNote,
    String blockerReason,
    String nextAction
) {
    public enum MaintenanceStatus {
        ACTIVE_OPEN_SOURCE,
        COMMERCIAL_VENDOR,
        LEGACY_SPECIALIZED
    }

    public enum Disposition {
        CANDIDATE,
        BLOCKED_VENDOR_ACCESS,
        REQUIRES_API_SELECTION
    }
}
