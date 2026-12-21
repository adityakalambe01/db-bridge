package com.innodaredevil.dbbridge.engine.connector.sqllegacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.Disposition;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfiles;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Verifies lifecycle, capability gating, and directed pair data-loss rules for
 * all 11 SQL Phase 5 legacy and specialized candidates.
 */
class Phase5LifecycleAndPairsTest {
    private final ConnectorCapabilities connectionOnly =
        new ConnectorCapabilities(true, false, false, false, false, false, false, false, false, false);
    private final ConnectorCapabilities readWriteNoDdl =
        new ConnectorCapabilities(true, true, true, true, false, false, true, false, false, true);

    @Test
    void enforcesLifecycleInvariantsAcrossAllPhase5Candidates() {
        for (var assessment : Phase5LegacyAssessments.all()) {
            var dialect = SqlDialectProfiles.findById(assessment.id()).orElseThrow();
            assertFalse(dialect.supportsDdl(), "No DDL claim for " + assessment.id());
            assertTrue(dialect.limitations() != null && !dialect.limitations().isEmpty(),
                "Explicit limitations required for " + assessment.id());
            if (assessment.disposition() == Disposition.BLOCKED_VENDOR_ACCESS) {
                assertFalse(dialect.embeddedFileMode() && assessment.blockerReason().isBlank(),
                    "Blocked candidate must carry rationale: " + assessment.id());
            }
        }
    }

    @Test
    void blocksUnverifiedDirectedPairsAndSurfacesDataLossPolicies() {
        for (var assessment : Phase5LegacyAssessments.all()) {
            var unsupported = SqlPairCompatibilityPlanner.evaluate(
                "postgresql", readWriteNoDdl, assessment.id(), connectionOnly, Set.of());
            assertEquals(PairStatus.UNSUPPORTED, unsupported.status(),
                "Connection-only target must remain unsupported: " + assessment.id());

            var gated = SqlPairCompatibilityPlanner.evaluate(
                "postgresql", readWriteNoDdl, assessment.id(), readWriteNoDdl, Set.of());
            assertEquals(PairStatus.REQUIRES_USER_DECISION, gated.status(),
                "Unverified pair must require user acknowledgement: " + assessment.id());
            assertTrue(gated.requiredPolicies().contains("lossy_or_non_resumable_ack"));
            assertTrue(gated.warnings().stream().anyMatch(w -> w.contains("DDL") || w.contains("checkpointing")));
        }
    }
}
