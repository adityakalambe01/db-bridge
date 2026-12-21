package com.innodaredevil.dbbridge.engine.connector.sqlprofile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.catalog.CatalogEntry;
import com.innodaredevil.dbbridge.engine.catalog.ConnectorCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class SqlDialectProfilesTest {
    @Test
    void coversAllPhase2Through5CatalogEntries() {
        for (String phase : List.of("SQL-P2", "SQL-P3", "SQL-P4", "SQL-P5")) {
            List<CatalogEntry> catalogEntries = ConnectorCatalog.byPhase(phase);
            assertFalse(catalogEntries.isEmpty(), "Expected catalog entries for " + phase);
            for (CatalogEntry entry : catalogEntries) {
                assertTrue(SqlDialectProfiles.findById(entry.id()).isPresent(),
                    "Missing SQL dialect profile for catalog entry: " + entry.id());
            }
        }
    }

    @Test
    void profilesNeverClaimUnverifiedDdlAndRecordCaveats() {
        for (SqlDialectProfile profile : SqlDialectProfiles.all()) {
            assertFalse(profile.supportsDdl(),
                "Unverified profile must not claim DDL support: " + profile.id());
            assertFalse(profile.wireCompatibilityCaveat() == null
                || profile.wireCompatibilityCaveat().isBlank(),
                "Profile must document wire/dialect caveat: " + profile.id());
            assertFalse(profile.licenseNote() == null || profile.licenseNote().isBlank(),
                "Profile must record license note: " + profile.id());
        }
    }

    @Test
    void filtersByPhaseAndTestAccess() {
        assertEquals(9, SqlDialectProfiles.byPhase("SQL-P2").size());
        assertTrue(SqlDialectProfiles.byTestAccess(SqlDialectProfile.TestAccess.EMBEDDED_LOCAL)
            .stream().anyMatch(p -> "h2".equals(p.id())));
        assertTrue(SqlDialectProfiles.findById("cockroachdb")
            .orElseThrow().serializationRetryRequired());
        assertTrue(SqlDialectProfiles.findById("snowflake")
            .orElseThrow().requiresStaging());
    }
}
