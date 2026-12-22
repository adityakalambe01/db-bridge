package com.innodaredevil.dbbridge.engine.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ReliabilityBudgetsTest {
    @Test
    void clampsBatchSizeWithinConfiguredBudget() {
        assertEquals(500, ReliabilityBudgets.clampBatchSize(0, ReliabilityBudgets.DEFAULT));
        assertEquals(250, ReliabilityBudgets.clampBatchSize(250, ReliabilityBudgets.DEFAULT));
        assertEquals(5_000, ReliabilityBudgets.clampBatchSize(50_000, ReliabilityBudgets.DEFAULT));
    }

    @Test
    void rejectsInvalidBudgetParameters() {
        assertThrows(IllegalArgumentException.class, () -> new ReliabilityBudgets.ExecutionBudget(
            1000, 500, 1, Duration.ofSeconds(5), Duration.ofSeconds(10), 2, 0.8));
        assertThrows(IllegalArgumentException.class, () -> new ReliabilityBudgets.ExecutionBudget(
            100, 500, 1, Duration.ofSeconds(5), Duration.ofSeconds(10), 20, 0.8));
    }

    @Test
    void reportsHonestResumeGuaranteesPerFamily() {
        assertEquals(
            ReliabilityBudgets.ResumeGuarantee.CHECKPOINTED_KEYSET,
            ReliabilityBudgets.resumeGuaranteeForFamily("sql"));
        assertTrue(ReliabilityBudgets.supportsSafeResume("document"));
        assertFalse(ReliabilityBudgets.supportsSafeResume("graph"));
        assertEquals(
            ReliabilityBudgets.ResumeGuarantee.UNSUPPORTED,
            ReliabilityBudgets.resumeGuaranteeForFamily("unknown-family"));
    }
}
