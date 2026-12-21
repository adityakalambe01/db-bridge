package com.innodaredevil.dbbridge.engine.connector.sqladvanced;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.sqladvanced.SpecializedSqlProfile.ApiSurface;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class Phase4SpecializedProfilesTest {
    @Test
    void coversAllFifteenPhase4CandidatesWithNoUnverifiedDdlClaims() {
        List<String> expected = List.of(
            "informix", "teradata", "nuodb", "voltdb", "spanner", "vitess",
            "pinot", "druid", "monetdb", "exasol", "timescaledb", "questdb",
            "influxdb", "iotdb", "tdengine");
        assertEquals(15, Phase4SpecializedProfiles.all().size());
        for (String id : expected) {
            var profile = Phase4SpecializedProfiles.findById(id).orElseThrow();
            assertFalse(profile.capabilities().schemaDdl(), "No DDL claim for " + id);
            assertFalse(profile.capabilities().checkpointing(), "No checkpoint claim for " + id);
            assertFalse(profile.unsupportedOperations().isEmpty(), "Must list unsupported ops for " + id);
        }
    }

    @Test
    void separatesReadOnlyOlapAndStoredProcAndDualApiSurfaces() {
        var sourceCaps = new ConnectorCapabilities(true, true, true, true, false, false, true, false, false, true);
        for (String ro : List.of("pinot", "druid", "voltdb")) {
            var p = Phase4SpecializedProfiles.findById(ro).orElseThrow();
            assertFalse(p.capabilities().boundedWrite(), ro + " must not advertise general JDBC writes");
            var eval = SqlPairCompatibilityPlanner.evaluate(
                "postgresql", sourceCaps, ro, p.capabilities(), Set.of());
            assertEquals(PairStatus.UNSUPPORTED, eval.status(), ro + " cannot be a general SQL write target");
        }

        assertEquals(ApiSurface.PG_EXTENSION,
            Phase4SpecializedProfiles.findById("timescaledb").orElseThrow().apiSurface());
        assertTrue(Phase4SpecializedProfiles.findById("tdengine").orElseThrow().licenseReviewRequired());
        for (String ts : List.of("questdb", "influxdb", "iotdb", "tdengine")) {
            assertTrue(Phase4SpecializedProfiles.findById(ts).orElseThrow().separatesSqlFromNativeWriteApi());
        }
    }
}
