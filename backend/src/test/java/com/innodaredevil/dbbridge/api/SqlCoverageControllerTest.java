package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcBoundary.GenericJdbcRequest;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class SqlCoverageControllerTest {
    private final SqlCoverageController controller = new SqlCoverageController();

    @Test
    void listsAndFiltersSqlDialectProfiles() {
        var phase2 = controller.profiles("SQL-P2", null);
        assertEquals(9, phase2.size());
        var embedded = controller.profiles(null, TestAccess.EMBEDDED_LOCAL);
        assertTrue(embedded.stream().anyMatch(p -> "h2".equals(p.id())));
        assertEquals(HttpStatus.OK, controller.profileById("cockroachdb").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.profileById("nonexistent").getStatusCode());
    }

    @Test
    void evaluatesCompatibilityAndGenericJdbcPolicy() {
        var full = new ConnectorCapabilities(true, true, true, true, true, true, true, true, true, true);
        var result = controller.compatibility(
            new SqlCoverageController.SqlCompatibilityRequest(
                "postgresql", full, "snowflake", full, Set.of()));
        assertEquals(PairStatus.REQUIRES_USER_DECISION, result.status());

        var jdbcDecision = controller.checkGenericJdbc(
            new GenericJdbcRequest("com.evil.Driver", "jdbc:evil://host/db", 30, 100, true, false, null));
        assertFalse(jdbcDecision.allowed());
    }
}
