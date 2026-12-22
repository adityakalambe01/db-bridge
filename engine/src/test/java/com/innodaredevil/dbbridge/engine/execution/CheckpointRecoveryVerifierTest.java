package com.innodaredevil.dbbridge.engine.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CheckpointRecoveryVerifierTest {
    @Test
    void resumesOnlyWhenCheckpointValidAndFamilySupportsIt() {
        var validSql = new CheckpointRecoveryVerifier.CheckpointObservation(
            "orders", 500, 1000, "500", true);
        assertEquals(
            CheckpointRecoveryVerifier.RecoveryAction.RESUME_FROM_CHECKPOINT,
            CheckpointRecoveryVerifier.decideRecovery("sql", validSql));

        assertEquals(
            CheckpointRecoveryVerifier.RecoveryAction.RESTART_ENTITY,
            CheckpointRecoveryVerifier.decideRecovery("graph", validSql));
    }

    @Test
    void quarantinesCorruptOrOutOfBoundsCheckpoints() {
        var badChecksum = new CheckpointRecoveryVerifier.CheckpointObservation(
            "orders", 500, 1000, "500", false);
        assertEquals(
            CheckpointRecoveryVerifier.RecoveryAction.QUARANTINE_CORRUPT_CHECKPOINT,
            CheckpointRecoveryVerifier.decideRecovery("sql", badChecksum));

        var impossibleCount = new CheckpointRecoveryVerifier.CheckpointObservation(
            "orders", 1500, 1000, "1500", true);
        assertEquals(
            CheckpointRecoveryVerifier.RecoveryAction.QUARANTINE_CORRUPT_CHECKPOINT,
            CheckpointRecoveryVerifier.decideRecovery("sql", impossibleCount));
    }

    @Test
    void detectsDuplicateKeysAndEvaluatesThroughputBudget() {
        Set<String> duplicates = CheckpointRecoveryVerifier.findDuplicateKeys(
            List.of("k1", "k2", "k1", "k3", "k2"));
        assertEquals(Set.of("k1", "k2"), duplicates);

        var ok = CheckpointRecoveryVerifier.evaluateThroughput(
            new CheckpointRecoveryVerifier.ThroughputSample(5_000, 1_000, 0.55),
            1_000.0,
            ReliabilityBudgets.DEFAULT);
        assertTrue(ok.withinBudget());

        var heapHigh = CheckpointRecoveryVerifier.evaluateThroughput(
            new CheckpointRecoveryVerifier.ThroughputSample(5_000, 1_000, 0.90),
            1_000.0,
            ReliabilityBudgets.DEFAULT);
        assertFalse(heapHigh.withinBudget());

        var heapNan = CheckpointRecoveryVerifier.evaluateThroughput(
            new CheckpointRecoveryVerifier.ThroughputSample(5_000, 1_000, Double.NaN),
            1_000.0,
            ReliabilityBudgets.DEFAULT);
        assertFalse(heapNan.withinBudget());
    }
}
