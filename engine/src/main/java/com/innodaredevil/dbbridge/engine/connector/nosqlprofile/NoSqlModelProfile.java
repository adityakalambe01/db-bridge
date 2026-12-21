package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.List;

/**
 * Provider- and API-surface-specific NoSQL model profile.
 * Wire or API compatibility never implies semantic equivalence, TTL preservation,
 * or migration-pair support.
 */
public record NoSqlModelProfile(
    String id,
    String displayName,
    String phase,
    ConnectorFamily family,
    TestAccess testAccess,
    String apiSurface,
    boolean preservesTtl,
    boolean supportsBoundedCursorScan,
    boolean supportsWrites,
    boolean requiresPartitionKey,
    boolean derivedIndexState,
    boolean preservesVectors,
    String semanticCaveat,
    String licenseNote,
    List<String> limitations,
    List<String> requiredPolicies
) {
    public enum TestAccess {
        EMBEDDED_LOCAL,
        DOCKER_OPEN_SOURCE,
        CLOUD_EMULATOR_OR_ACCOUNT,
        VENDOR_COMMERCIAL_ENV,
        EVALUATION_ONLY
    }

    public NoSqlModelProfile {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("NoSQL profile id is required");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("NoSQL profile displayName is required");
        }
        if (phase == null || phase.isBlank()) {
            throw new IllegalArgumentException("NoSQL profile phase is required");
        }
        if (apiSurface == null || apiSurface.isBlank()) {
            throw new IllegalArgumentException("NoSQL profile apiSurface is required for " + id);
        }
        if (family == null || testAccess == null) {
            throw new IllegalArgumentException("family and testAccess required for " + id);
        }
        limitations = limitations == null ? List.of() : List.copyOf(limitations);
        requiredPolicies = requiredPolicies == null ? List.of() : List.copyOf(requiredPolicies);
    }
}
