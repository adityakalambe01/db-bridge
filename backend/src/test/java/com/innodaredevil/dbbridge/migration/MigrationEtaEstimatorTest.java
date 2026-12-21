package com.innodaredevil.dbbridge.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.migration.MigrationEtaEstimator.TimingSnapshot;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class MigrationEtaEstimatorTest {
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void returnsUnavailableWhenNotStartedOrUnknownTotal() {
        TimingSnapshot unstarted = MigrationEtaEstimator.estimate(
            MigrationJobStatus.CREATED, null, null, START, 100L, 0L, null);
        assertFalse(unstarted.etaAvailable());
        assertEquals("UNAVAILABLE", unstarted.confidence());

        TimingSnapshot unknownTotal = MigrationEtaEstimator.estimate(
            MigrationJobStatus.RUNNING, START, null, START.plusSeconds(10), null, 100L, null);
        assertFalse(unknownTotal.etaAvailable());
        assertNull(unknownTotal.estimatedRemainingMillis());
        assertEquals("Total record count is unknown", unknownTotal.unavailableReason());
    }

    @Test
    void returnsUnavailableForZeroProgressOrStall() {
        TimingSnapshot zero = MigrationEtaEstimator.estimate(
            MigrationJobStatus.RUNNING, START, null, START.plusSeconds(5), 1000L, 0L, null);
        assertFalse(zero.etaAvailable());

        TimingSnapshot stalled = MigrationEtaEstimator.estimate(
            MigrationJobStatus.RUNNING, START, null, START.plusSeconds(20), 1000L, 200L, 0L);
        assertFalse(stalled.etaAvailable());
        assertEquals("No active throughput observed", stalled.unavailableReason());
    }

    @Test
    void computesEtaAndCompletesAtTerminalState() {
        TimingSnapshot running = MigrationEtaEstimator.estimate(
            MigrationJobStatus.RUNNING, START, null, START.plusSeconds(10), 1000L, 500L, null);
        assertTrue(running.etaAvailable());
        assertEquals(10_000L, running.elapsedMillis());
        assertEquals(50.0, running.recordsPerSecond(), 0.01);
        assertEquals(10_000L, running.estimatedRemainingMillis());
        assertEquals("MEDIUM", running.confidence());

        TimingSnapshot done = MigrationEtaEstimator.estimate(
            MigrationJobStatus.COMPLETED, START, START.plusSeconds(20), START.plusSeconds(99), 1000L, 1000L, null);
        assertFalse(done.etaAvailable());
        assertEquals(20_000L, done.elapsedMillis());
        assertEquals(0L, done.estimatedRemainingMillis());
        assertEquals("COMPLETE", done.confidence());
    }
}
