package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NoSqlModelProfilesTest {
    @Test
    void allProfileIdsAreUniqueAndNonEmpty() {
        Set<String> seen = new HashSet<>();
        for (NoSqlModelProfile profile : NoSqlModelProfiles.all()) {
            assertTrue(seen.add(profile.id()), "Duplicate NoSQL profile id: " + profile.id());
            assertFalse(profile.semanticCaveat().isBlank(), "Missing caveat for: " + profile.id());
            assertFalse(profile.licenseNote().isBlank(), "Missing licenseNote for: " + profile.id());
        }
        assertTrue(NoSqlModelProfiles.all().size() >= 55);
    }

    @Test
    void keepsCloudAndMultiModelApiSurfacesDistinct() {
        assertTrue(NoSqlModelProfiles.findById("cosmosdb-nosql").isPresent());
        assertTrue(NoSqlModelProfiles.findById("cosmosdb-mongo").isPresent());
        assertTrue(NoSqlModelProfiles.findById("cosmosdb-cassandra").isPresent());
        assertTrue(NoSqlModelProfiles.findById("cosmosdb-gremlin").isPresent());

        var neptuneGremlin = NoSqlModelProfiles.findById("neptune-gremlin").orElseThrow();
        var neptuneCypher = NoSqlModelProfiles.findById("neptune-opencypher").orElseThrow();
        assertNotEquals(neptuneGremlin.apiSurface(), neptuneCypher.apiSurface());

        var scyllaKv = NoSqlModelProfiles.findById("scylladb-kv").orElseThrow();
        var scyllaWide = NoSqlModelProfiles.findById("scylladb-wide").orElseThrow();
        assertEquals(ConnectorFamily.KEY_VALUE, scyllaKv.family());
        assertEquals(ConnectorFamily.WIDE_COLUMN, scyllaWide.family());

        assertTrue(NoSqlModelProfiles.findById("arangodb-doc").isPresent());
        assertTrue(NoSqlModelProfiles.findById("arangodb-graph").isPresent());
        assertTrue(NoSqlModelProfiles.findById("arangodb-multi").isPresent());
    }

    @Test
    void separatesVectorBacklogAndMarksSpecialCasesTruthfully() {
        var vectors = NoSqlModelProfiles.byPhase("VECTOR-BACKLOG");
        assertEquals(6, vectors.size());
        assertTrue(vectors.stream().allMatch(NoSqlModelProfile::preservesVectors));

        var prometheus = NoSqlModelProfiles.findById("prometheus").orElseThrow();
        assertFalse(prometheus.supportsBoundedCursorScan());
        assertEquals("remote-write-only", prometheus.apiSurface());

        var ozone = NoSqlModelProfiles.findById("apache-ozone").orElseThrow();
        assertEquals(TestAccess.EVALUATION_ONLY, ozone.testAccess());
        assertFalse(ozone.supportsWrites());
    }
}
