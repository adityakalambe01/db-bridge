package com.innodaredevil.dbbridge.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MigrationJobStatusTest {
    @Test
    void allowsExpectedLifecycleTransitions() {
        assertTrue(MigrationJobStatus.CREATED.canTransitionTo(MigrationJobStatus.QUEUED));
        assertTrue(MigrationJobStatus.QUEUED.canTransitionTo(MigrationJobStatus.RUNNING));
        assertTrue(MigrationJobStatus.RUNNING.canTransitionTo(MigrationJobStatus.VALIDATING));
        assertTrue(MigrationJobStatus.VALIDATING.canTransitionTo(MigrationJobStatus.COMPLETED));
        assertTrue(MigrationJobStatus.VALIDATING.canTransitionTo(MigrationJobStatus.COMPLETED_WITH_WARNINGS));
        assertTrue(MigrationJobStatus.RUNNING.canTransitionTo(MigrationJobStatus.CANCELLED));
        assertTrue(MigrationJobStatus.RUNNING.canTransitionTo(MigrationJobStatus.FAILED));
    }

    @Test
    void rejectsIllegalAndTerminalTransitions() {
        assertFalse(MigrationJobStatus.CREATED.canTransitionTo(MigrationJobStatus.COMPLETED));
        assertFalse(MigrationJobStatus.COMPLETED.canTransitionTo(MigrationJobStatus.RUNNING));
        assertFalse(MigrationJobStatus.FAILED.canTransitionTo(MigrationJobStatus.QUEUED));
        assertThrows(IllegalStateException.class,
            () -> MigrationJobStatus.CREATED.assertCanTransitionTo(MigrationJobStatus.COMPLETED));
        assertThrows(IllegalStateException.class,
            () -> MigrationJobStatus.CANCELLED.assertCanTransitionTo(MigrationJobStatus.RUNNING));
    }
}
