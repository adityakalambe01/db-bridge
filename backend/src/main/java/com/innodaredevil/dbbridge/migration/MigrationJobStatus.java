package com.innodaredevil.dbbridge.migration;

import java.util.EnumSet;
import java.util.Set;

/**
 * Migration job lifecycle states with strict transition validation.
 */
public enum MigrationJobStatus {
    CREATED,
    QUEUED,
    RUNNING,
    VALIDATING,
    COMPLETED,
    COMPLETED_WITH_WARNINGS,
    FAILED,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED
            || this == COMPLETED_WITH_WARNINGS
            || this == FAILED
            || this == CANCELLED;
    }

    public Set<MigrationJobStatus> allowedNext() {
        return switch (this) {
            case CREATED -> EnumSet.of(QUEUED, CANCELLED, FAILED);
            case QUEUED -> EnumSet.of(RUNNING, CANCELLED, FAILED);
            case RUNNING -> EnumSet.of(VALIDATING, FAILED, CANCELLED);
            case VALIDATING -> EnumSet.of(COMPLETED, COMPLETED_WITH_WARNINGS, FAILED, CANCELLED);
            case COMPLETED, COMPLETED_WITH_WARNINGS, FAILED, CANCELLED -> EnumSet.noneOf(MigrationJobStatus.class);
        };
    }

    public boolean canTransitionTo(MigrationJobStatus target) {
        return target != null && allowedNext().contains(target);
    }

    public void assertCanTransitionTo(MigrationJobStatus target) {
        if (!canTransitionTo(target)) {
            throw new IllegalStateException(
                "Invalid migration state transition: " + this + " -> " + target);
        }
    }
}
