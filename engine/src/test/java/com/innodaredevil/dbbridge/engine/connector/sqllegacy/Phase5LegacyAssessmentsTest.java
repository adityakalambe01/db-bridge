package com.innodaredevil.dbbridge.engine.connector.sqllegacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.catalog.ConnectorCatalog;
import com.innodaredevil.dbbridge.engine.connector.sqllegacy.LegacySqlAssessment.Disposition;
import org.junit.jupiter.api.Test;

class Phase5LegacyAssessmentsTest {
    @Test
    void assessesEveryPhase5CatalogEntryWithBlockerAndNextAction() {
        var catalogEntries = ConnectorCatalog.byPhase("SQL-P5");
        assertEquals(11, catalogEntries.size());
        assertEquals(11, Phase5LegacyAssessments.all().size());

        for (var entry : catalogEntries) {
            var a = Phase5LegacyAssessments.findById(entry.id()).orElseThrow();
            assertFalse(a.blockerReason() == null || a.blockerReason().isBlank(),
                "Missing blockerReason for " + entry.id());
            assertFalse(a.nextAction() == null || a.nextAction().isBlank(),
                "Missing nextAction for " + entry.id());
            assertFalse(a.licenseNote() == null || a.licenseNote().isBlank(),
                "Missing licenseNote for " + entry.id());
        }
    }

    @Test
    void separatesMultiModelAndRawKvFromGeneralSql() {
        assertEquals(Disposition.REQUIRES_API_SELECTION,
            Phase5LegacyAssessments.findById("foundationdb").orElseThrow().disposition());
        assertEquals(Disposition.REQUIRES_API_SELECTION,
            Phase5LegacyAssessments.findById("virtuoso").orElseThrow().disposition());
        assertEquals(Disposition.REQUIRES_API_SELECTION,
            Phase5LegacyAssessments.findById("opentsdb").orElseThrow().disposition());
        assertTrue(Phase5LegacyAssessments.findById("ignite").orElseThrow().apiScope().contains("KV"));
        assertEquals(Disposition.BLOCKED_VENDOR_ACCESS,
            Phase5LegacyAssessments.findById("interbase").orElseThrow().disposition());
    }
}
