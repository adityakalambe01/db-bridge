package com.innodaredevil.dbbridge.engine.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SqlPairCompatibilityPlannerTest {
    private final ConnectorCapabilities connectionOnly =
        new ConnectorCapabilities(true, false, false, false, false, false, false, false, false, false);
    private final ConnectorCapabilities fullCaps =
        new ConnectorCapabilities(true, true, true, true, true, true, true, true, true, true);
    private final ConnectorCapabilities noDdlNoCheckpoint =
        new ConnectorCapabilities(true, true, true, true, false, false, true, true, false, true);

    @Test
    void connectionOnlyIsAlwaysUnsupported() {
        var result = SqlPairCompatibilityPlanner.evaluate(
            "postgresql", connectionOnly, "mysql", fullCaps, Set.of());
        assertEquals(PairStatus.UNSUPPORTED, result.status());
    }

    @Test
    void stagingTargetRequiresOperatorPolicy() {
        var blocked = SqlPairCompatibilityPlanner.evaluate(
            "postgresql", fullCaps, "snowflake", fullCaps, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, blocked.status());
        assertTrue(blocked.requiredPolicies().contains("staging_config"));

        var approved = SqlPairCompatibilityPlanner.evaluate(
            "postgresql", fullCaps, "snowflake", fullCaps, Set.of("staging_config"));
        assertEquals(PairStatus.SUPPORTED_WITH_RESTRICTIONS, approved.status());
    }

    @Test
    void distributedTargetSurfacesRetryWarning() {
        var result = SqlPairCompatibilityPlanner.evaluate(
            "postgresql", fullCaps, "cockroachdb", noDdlNoCheckpoint,
            Set.of("lossy_or_non_resumable_ack"));
        assertEquals(PairStatus.SUPPORTED_WITH_RESTRICTIONS, result.status());
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("serialization retry")));
    }

    @Test
    void fullCapabilitiesWithoutRestrictionsAreSupported() {
        var result = SqlPairCompatibilityPlanner.evaluate(
            "postgresql", fullCaps, "mysql", fullCaps, Set.of());
        assertEquals(PairStatus.SUPPORTED, result.status());
    }
}
