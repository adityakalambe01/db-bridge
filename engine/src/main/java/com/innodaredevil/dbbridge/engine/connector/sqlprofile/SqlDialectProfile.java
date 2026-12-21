package com.innodaredevil.dbbridge.engine.connector.sqlprofile;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.List;

/**
 * Provider-specific SQL dialect and capability profile. Wire compatibility or
 * generic JDBC connectivity never implies inherited DDL, transaction, or
 * migration-pair support.
 */
public record SqlDialectProfile(
    String id,
    String displayName,
    String phase,
    ConnectorFamily family,
    TestAccess testAccess,
    String identifierQuote,
    PaginationStyle paginationStyle,
    boolean supportsDdl,
    boolean supportsTransactions,
    boolean supportsBulkLoad,
    boolean requiresStaging,
    boolean embeddedFileMode,
    boolean serializationRetryRequired,
    String wireCompatibilityCaveat,
    String licenseNote,
    List<String> limitations
) {
    public enum TestAccess {
        EMBEDDED_LOCAL,
        DOCKER_OPEN_SOURCE,
        CLOUD_EMULATOR_OR_ACCOUNT,
        VENDOR_COMMERCIAL_ENV
    }

    public enum PaginationStyle {
        LIMIT_OFFSET,
        OFFSET_FETCH,
        ROWNUM_OR_FETCH,
        CURSOR_ONLY,
        TIME_RANGE_PARTITION,
        NONE_OR_API_SPECIFIC
    }

    public SqlDialectProfile {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Dialect profile id is required");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Dialect profile displayName is required");
        }
        if (phase == null || phase.isBlank()) {
            throw new IllegalArgumentException("Dialect profile phase is required");
        }
        if (family == null || testAccess == null || paginationStyle == null) {
            throw new IllegalArgumentException("family, testAccess, paginationStyle required for " + id);
        }
        limitations = limitations == null ? List.of() : List.copyOf(limitations);
    }
}
