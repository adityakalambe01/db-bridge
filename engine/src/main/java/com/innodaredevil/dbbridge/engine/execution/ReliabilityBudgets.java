package com.innodaredevil.dbbridge.engine.execution;

import java.time.Duration;
import java.util.Map;

/**
 * Default operational limits and honest resume semantics per connector family.
 * Avoids blanket exactly-once claims where a target cannot guarantee safe resume.
 */
public final class ReliabilityBudgets {
    public enum ResumeGuarantee {
        CHECKPOINTED_KEYSET,
        IDEMPOTENT_UPSERT,
        RESTART_FROM_START,
        UNSUPPORTED
    }

    public record ExecutionBudget(
        int defaultBatchSize,
        int maxBatchSize,
        int maxConcurrentJobs,
        Duration connectTimeout,
        Duration readTimeout,
        int maxRetries,
        double heapPressureThreshold
    ) {
        public ExecutionBudget {
            if (defaultBatchSize <= 0 || maxBatchSize < defaultBatchSize) {
                throw new IllegalArgumentException(
                    "defaultBatchSize must be positive and <= maxBatchSize");
            }
            if (maxConcurrentJobs <= 0) {
                throw new IllegalArgumentException("maxConcurrentJobs must be positive");
            }
            if (connectTimeout == null || connectTimeout.isZero() || connectTimeout.isNegative()) {
                throw new IllegalArgumentException("connectTimeout must be positive");
            }
            if (readTimeout == null || readTimeout.isZero() || readTimeout.isNegative()) {
                throw new IllegalArgumentException("readTimeout must be positive");
            }
            if (maxRetries < 0 || maxRetries > 10) {
                throw new IllegalArgumentException("maxRetries must be between 0 and 10");
            }
            if (heapPressureThreshold <= 0.1 || heapPressureThreshold >= 1.0) {
                throw new IllegalArgumentException(
                    "heapPressureThreshold must be strictly between 0.1 and 1.0");
            }
        }
    }

    public static final ExecutionBudget DEFAULT = new ExecutionBudget(
        500,
        5_000,
        2,
        Duration.ofSeconds(10),
        Duration.ofSeconds(60),
        3,
        0.80
    );

    private static final Map<String, ResumeGuarantee> FAMILY_RESUME_GUARANTEES = Map.of(
        "sql", ResumeGuarantee.CHECKPOINTED_KEYSET,
        "document", ResumeGuarantee.IDEMPOTENT_UPSERT,
        "key-value", ResumeGuarantee.IDEMPOTENT_UPSERT,
        "wide-column", ResumeGuarantee.RESTART_FROM_START,
        "graph", ResumeGuarantee.RESTART_FROM_START,
        "search", ResumeGuarantee.IDEMPOTENT_UPSERT,
        "time-series", ResumeGuarantee.RESTART_FROM_START,
        "vector", ResumeGuarantee.IDEMPOTENT_UPSERT
    );

    private ReliabilityBudgets() {
    }

    public static ResumeGuarantee resumeGuaranteeForFamily(String family) {
        if (family == null || family.isBlank()) {
            return ResumeGuarantee.UNSUPPORTED;
        }
        return FAMILY_RESUME_GUARANTEES.getOrDefault(
            family.trim().toLowerCase(),
            ResumeGuarantee.UNSUPPORTED
        );
    }

    public static boolean supportsSafeResume(String family) {
        ResumeGuarantee guarantee = resumeGuaranteeForFamily(family);
        return guarantee == ResumeGuarantee.CHECKPOINTED_KEYSET
            || guarantee == ResumeGuarantee.IDEMPOTENT_UPSERT;
    }

    public static int clampBatchSize(int requested, ExecutionBudget budget) {
        if (requested <= 0) {
            return budget.defaultBatchSize();
        }
        return Math.min(requested, budget.maxBatchSize());
    }
}
