package com.innodaredevil.dbbridge.engine.connector.sqladvanced;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess;
import java.util.List;

/**
 * Detailed capability and API-surface profile for Phase 4 advanced and
 * specialized databases. Wire compatibility or JDBC connectivity never implies
 * general read/write SQL support.
 */
public record SpecializedSqlProfile(
    String id,
    String displayName,
    ApiSurface apiSurface,
    TestAccess testAccess,
    String driverOrApi,
    String licenseNote,
    boolean licenseReviewRequired,
    boolean separatesSqlFromNativeWriteApi,
    ConnectorCapabilities capabilities,
    List<String> unsupportedOperations,
    String deploymentNotes
) {
    public enum ApiSurface {
        GENERAL_SQL,
        READ_ONLY_OLAP,
        STORED_PROC_SQL,
        SHARDED_PROXY,
        PG_EXTENSION,
        TIME_SERIES_DUAL_API
    }

    public SpecializedSqlProfile {
        unsupportedOperations = unsupportedOperations == null ? List.of() : List.copyOf(unsupportedOperations);
    }
}
