package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class NoSqlCoverageControllerTest {
    private static final ConnectorCapabilities FULL = new ConnectorCapabilities(
        true, true, true, true, false, false, true, true, true, true);
    private final NoSqlCoverageController controller = new NoSqlCoverageController();

    @Test
    void filtersProfilesByPhaseFamilyAndTestAccess() {
        var vectors = controller.profiles("VECTOR-BACKLOG", ConnectorFamily.VECTOR, null);
        assertEquals(6, vectors.size());

        var evalOnly = controller.profiles(null, null, TestAccess.EVALUATION_ONLY);
        assertFalse(evalOnly.isEmpty());
        assertEquals("apache-ozone", evalOnly.getFirst().id());
    }

    @Test
    void returnsProfileOrNotFoundAndEvaluatesPairs() {
        assertEquals(HttpStatus.OK, controller.profileById("neo4j").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.profileById("unknown-nosql").getStatusCode());

        var req = new NoSqlCoverageController.NoSqlCompatibilityRequest(
            "prometheus", FULL, "victoria-metrics", FULL, Set.of());
        var res = controller.compatibility(req);
        assertEquals(PairStatus.UNSUPPORTED, res.status());
        assertTrue(res.rationale().contains("remote-write-only"));
    }
}
