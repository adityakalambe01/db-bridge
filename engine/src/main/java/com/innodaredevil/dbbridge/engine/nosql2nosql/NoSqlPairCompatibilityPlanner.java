package com.innodaredevil.dbbridge.engine.nosql2nosql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Computes source-to-target NoSQL pair compatibility from declared capabilities and
 * family-specific policy keys without vendor-specific branching chains.
 */
public final class NoSqlPairCompatibilityPlanner {
    private NoSqlPairCompatibilityPlanner() {}

    public enum CompatibilityStatus {
        SUPPORTED,
        RESTRICTED,
        NEEDS_USER_DECISION,
        UNSUPPORTED
    }

    public record CompatibilityResult(
        CompatibilityStatus status,
        List<String> requiredPolicies,
        List<String> lossWarnings,
        String summary
    ) {}

    public static CompatibilityResult evaluate(
        ConnectorFamily sourceFamily,
        ConnectorCapabilities sourceCaps,
        ConnectorFamily targetFamily,
        ConnectorCapabilities targetCaps,
        Set<String> suppliedPolicies
    ) {
        Set<String> supplied = suppliedPolicies == null ? Set.of() : suppliedPolicies;
        if (!sourceCaps.boundedRead()) {
            return new CompatibilityResult(
                CompatibilityStatus.UNSUPPORTED, List.of(), List.of(),
                "Source connector does not declare bounded read capability");
        }
        if (!targetCaps.boundedWrite()) {
            return new CompatibilityResult(
                CompatibilityStatus.UNSUPPORTED, List.of(), List.of(),
                "Target connector does not declare bounded write capability");
        }

        List<String> required = new ArrayList<>(requiredPoliciesFor(targetFamily));
        List<String> missing = required.stream().filter(p -> !supplied.contains(p)).toList();
        List<String> warnings = new ArrayList<>();

        if (sourceFamily != targetFamily) {
            warnings.add("Cross-family migration (" + sourceFamily + " -> " + targetFamily
                + ") may alter consistency, indexing, TTL, or identity semantics");
        }

        if (!missing.isEmpty()) {
            return new CompatibilityResult(
                CompatibilityStatus.NEEDS_USER_DECISION,
                missing,
                List.copyOf(warnings),
                "Explicit policies required before writes: " + String.join(", ", missing));
        }

        if (sourceFamily == targetFamily) {
            return new CompatibilityResult(
                CompatibilityStatus.SUPPORTED,
                List.of(),
                List.copyOf(warnings),
                "Same-family migration supported with declared read/write capabilities");
        }

        return new CompatibilityResult(
            CompatibilityStatus.RESTRICTED,
            List.of(),
            List.copyOf(warnings),
            "Cross-family migration permitted with explicit policies; review loss report");
    }

    public static List<String> requiredPoliciesFor(ConnectorFamily targetFamily) {
        return switch (targetFamily) {
            case KEY_VALUE -> List.of("key_encoding", "ttl_policy", "collision_policy");
            case WIDE_COLUMN -> List.of("partition_key", "clustering_key");
            case GRAPH -> List.of("vertex_identity", "edge_direction_policy");
            case SEARCH -> List.of("analyzer_mapping", "index_settings");
            case TIME_SERIES -> List.of("timestamp_field", "retention_policy");
            case VECTOR -> List.of("vector_dimensions", "distance_metric");
            case DOCUMENT -> List.of("id_policy", "collision_policy");
            case SQL -> List.of("normalization_strategy", "unknown_field_policy");
        };
    }
}
