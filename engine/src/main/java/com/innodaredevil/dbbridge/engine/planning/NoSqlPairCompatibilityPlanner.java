package com.innodaredevil.dbbridge.engine.planning;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfiles;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairCompatibilityResult;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Computes directed NoSQL source-to-target compatibility strictly from declared
 * capabilities and provider model profiles. Never hides TTL, partition, edge,
 * analyzer, retention, or vector-metric loss behind a generic layer.
 */
public final class NoSqlPairCompatibilityPlanner {
    private NoSqlPairCompatibilityPlanner() {}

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
        NoSqlModelProfile source = NoSqlModelProfiles.findById(sourceId).orElse(null);
        NoSqlModelProfile target = NoSqlModelProfiles.findById(targetId).orElse(null);

        if (source != null && source.testAccess() == TestAccess.EVALUATION_ONLY) {
            return unsupported(sourceId, targetId,
                "Source " + source.displayName() + " is evaluation-only and not a database connector");
        }
        if (target != null && target.testAccess() == TestAccess.EVALUATION_ONLY) {
            return unsupported(sourceId, targetId,
                "Target " + target.displayName() + " is evaluation-only and not a database connector");
        }
        if (!sourceCaps.boundedRead() || (source != null && !source.supportsBoundedCursorScan())) {
            return unsupported(sourceId, targetId,
                "Source does not support bounded cursor/range reads (e.g. remote-write-only surface)");
        }
        if (!targetCaps.boundedWrite() || (target != null && !target.supportsWrites())) {
            return unsupported(sourceId, targetId,
                "Target does not support bounded writes");
        }
        if (source != null && target != null && !familiesCompatible(source.family(), target.family())) {
            return unsupported(sourceId, targetId,
                "Incompatible NoSQL model families: " + source.family() + " -> " + target.family());
        }

        Set<String> required = new LinkedHashSet<>();
        List<String> warnings = new ArrayList<>();

        if (source == null) {
            required.add("unknown_provider_profile_ack");
            warnings.add("Unknown source NoSQL profile '" + sourceId + "'; model semantics cannot be verified");
        }
        if (target == null) {
            required.add("unknown_provider_profile_ack");
            warnings.add("Unknown target NoSQL profile '" + targetId + "'; model semantics cannot be verified");
        }
        if (target != null && "remote-write-only".equalsIgnoreCase(target.apiSurface())) {
            warnings.add("Target " + target.displayName() + " accepts remote-write ingestion only");
        }

        collectProfileRules(source, target, required, warnings);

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
                "Supported with documented model restrictions for " + sourceId + " -> " + targetId);
        }
        return new PairCompatibilityResult(
            sourceId, targetId, PairStatus.SUPPORTED,
            List.of(), List.of(),
            "Directed NoSQL pair satisfies model semantics, bounded I/O, and checkpointing");
    }

    private static void collectProfileRules(
        NoSqlModelProfile source,
        NoSqlModelProfile target,
        Set<String> required,
        List<String> warnings
    ) {
        if (source != null && target != null && source.preservesTtl() && !target.preservesTtl()) {
            required.add("ttl_loss_policy");
            warnings.add("Source preserves TTL/expiry but target does not");
        }
        if (source != null && source.preservesVectors()) {
            required.add("vector_metric_and_dimension_policy");
            warnings.add("Preserve exact vectors; never call external embedding services");
        }
        if (target != null && target.preservesVectors()) {
            required.add("vector_metric_and_dimension_policy");
        }
        if (target != null && target.requiresPartitionKey()) {
            required.add("partition_key_policy");
            warnings.add("Target " + target.displayName() + " requires partition-key-aware queries");
        }
        if (target != null && target.derivedIndexState()) {
            required.add("reindex_and_analyzer_policy");
            warnings.add("Target " + target.displayName() + " holds derived index/analyzer state");
        }
        if (source != null) {
            required.addAll(source.requiredPolicies());
            if (source.derivedIndexState()) {
                warnings.add("Source " + source.displayName() + " index state may not reconstruct unstored fields");
            }
        }
        if (target != null) {
            required.addAll(target.requiredPolicies());
        }
    }

    private static boolean familiesCompatible(ConnectorFamily source, ConnectorFamily target) {
        if (source == target) {
            return true;
        }
        return (source == ConnectorFamily.DOCUMENT && (target == ConnectorFamily.KEY_VALUE || target == ConnectorFamily.SEARCH))
            || (source == ConnectorFamily.KEY_VALUE && target == ConnectorFamily.DOCUMENT)
            || (source == ConnectorFamily.SEARCH && target == ConnectorFamily.DOCUMENT);
    }

    private static PairCompatibilityResult unsupported(String sourceId, String targetId, String reason) {
        return new PairCompatibilityResult(
            sourceId, targetId, PairStatus.UNSUPPORTED,
            List.of(), List.of(reason), reason);
    }
}
