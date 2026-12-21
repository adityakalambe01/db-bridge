package com.innodaredevil.dbbridge.engine.planning;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfiles;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Computes directed SQL source-to-target compatibility strictly from declared
 * capabilities and provider dialect profiles, never from connection success alone.
 */
public final class SqlPairCompatibilityPlanner {
    private SqlPairCompatibilityPlanner() {}

    public enum PairStatus {
        SUPPORTED,
        SUPPORTED_WITH_RESTRICTIONS,
        REQUIRES_USER_DECISION,
        UNSUPPORTED
    }

    public record PairCompatibilityResult(
        String sourceId,
        String targetId,
        PairStatus status,
        List<String> requiredPolicies,
        List<String> warnings,
        String rationale
    ) {}

    public static PairCompatibilityResult evaluate(
        String sourceId,
        ConnectorCapabilities sourceCaps,
        String targetId,
        ConnectorCapabilities targetCaps,
        Set<String> suppliedPolicies
    ) {
        if (sourceCaps == null || targetCaps == null) {
            throw new IllegalArgumentException("Source and target capabilities are required");
        }
        Set<String> policies = suppliedPolicies == null ? Set.of() : suppliedPolicies;
        List<String> required = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (!sourceCaps.boundedRead() || !targetCaps.boundedWrite()) {
            return new PairCompatibilityResult(
                sourceId, targetId, PairStatus.UNSUPPORTED,
                List.of(), List.of("Missing bounded read on source or bounded write on target"),
                "Connection alone does not enable a migration pair");
        }

        SqlDialectProfile sourceProfile = SqlDialectProfiles.findById(sourceId).orElse(null);
        SqlDialectProfile targetProfile = SqlDialectProfiles.findById(targetId).orElse(null);

        if (sourceProfile != null && sourceProfile.serializationRetryRequired()) {
            warnings.add("Source " + sourceProfile.displayName() + " requires serialization retry handling");
        }
        if (targetProfile != null) {
            if (targetProfile.serializationRetryRequired()) {
                warnings.add("Target " + targetProfile.displayName() + " requires serialization retry handling");
            }
            if (targetProfile.requiresStaging()) {
                required.add("staging_config");
                warnings.add("Target " + targetProfile.displayName() + " requires operator-configured staging");
            }
            if (!targetProfile.supportsTransactions()) {
                warnings.add("Target " + targetProfile.displayName() + " does not provide ACID OLTP transactions");
            }
            if (targetProfile.embeddedFileMode()) {
                warnings.add("Target " + targetProfile.displayName() + " enforces local file-path policy");
            }
        }
        if (!targetCaps.schemaDdl()) {
            warnings.add("Target does not advertise DDL generation; pre-create target schema");
        }
        if (!sourceCaps.checkpointing() || !targetCaps.transactions()) {
            required.add("lossy_or_non_resumable_ack");
            warnings.add("Pair lacks full checkpointing or transactional target guarantees");
        }

        List<String> missing = required.stream().filter(p -> !policies.contains(p)).toList();
        if (!missing.isEmpty()) {
            return new PairCompatibilityResult(
                sourceId, targetId, PairStatus.REQUIRES_USER_DECISION,
                missing, List.copyOf(warnings),
                "Explicit operator policy required before migrating " + sourceId + " -> " + targetId);
        }
        if (!warnings.isEmpty()) {
            return new PairCompatibilityResult(
                sourceId, targetId, PairStatus.SUPPORTED_WITH_RESTRICTIONS,
                List.of(), List.copyOf(warnings),
                "Supported with documented restrictions for " + sourceId + " -> " + targetId);
        }
        return new PairCompatibilityResult(
            sourceId, targetId, PairStatus.SUPPORTED,
            List.of(), List.of(),
            "Directed SQL pair satisfies bounded read/write, transactions, and checkpointing");
    }
}
