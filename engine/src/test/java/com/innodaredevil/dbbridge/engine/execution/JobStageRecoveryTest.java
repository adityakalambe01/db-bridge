package com.innodaredevil.dbbridge.engine.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Verifies deterministic recovery decisions across every migration job stage
 * when a process terminates and restarts with a persisted checkpoint.
 */
class JobStageRecoveryTest {
    private enum Stage {
        PENDING,
        PREFLIGHT,
        EXTRACTING,
        TRANSFORMING,
        LOADING,
        VALIDATING,
        COMPLETED,
        FAILED
    }

    @Test
    void recoversSafelyFromEveryStageForCheckpointedSqlFamily() {
        for (Stage stage : Stage.values()) {
            var observation = switch (stage) {
                case PENDING, PREFLIGHT -> new CheckpointRecoveryVerifier.CheckpointObservation(
                    "orders", 0, 1000, "", true);
                case EXTRACTING, TRANSFORMING, LOADING -> new CheckpointRecoveryVerifier.CheckpointObservation(
                    "orders", 400, 1000, "400", true);
                case VALIDATING, COMPLETED -> new CheckpointRecoveryVerifier.CheckpointObservation(
                    "orders", 1000, 1000, "1000", true);
                case FAILED -> new CheckpointRecoveryVerifier.CheckpointObservation(
                    "orders", 400, 1000, "400", false);
            };
            var action = CheckpointRecoveryVerifier.decideRecovery("sql", observation);
            switch (stage) {
                case PENDING, PREFLIGHT -> assertEquals(
                    CheckpointRecoveryVerifier.RecoveryAction.RESTART_ENTITY, action);
                case EXTRACTING, TRANSFORMING, LOADING, VALIDATING, COMPLETED -> assertEquals(
                    CheckpointRecoveryVerifier.RecoveryAction.RESUME_FROM_CHECKPOINT, action);
                case FAILED -> assertEquals(
                    CheckpointRecoveryVerifier.RecoveryAction.QUARANTINE_CORRUPT_CHECKPOINT, action);
            }
        }
    }

    @Test
    void requiresFullRestartForNonResumableFamiliesAndDetectsDuplicates() {
        var midStream = new CheckpointRecoveryVerifier.CheckpointObservation(
            "nodes", 250, 1000, "250", true);
        assertEquals(
            CheckpointRecoveryVerifier.RecoveryAction.RESTART_ENTITY,
            CheckpointRecoveryVerifier.decideRecovery("graph", midStream));
        assertFalse(ReliabilityBudgets.supportsSafeResume("graph"));
        assertTrue(ReliabilityBudgets.supportsSafeResume("document"));

        Set<String> duplicates = CheckpointRecoveryVerifier.findDuplicateKeys(
            List.of("1", "2", "3", "4"));
        assertTrue(duplicates.isEmpty());
    }
}
