package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.nosql2sql.NormalizationPlanner.Strategy;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NoSqlToSqlControllerTest {
    private final NoSqlToSqlController controller = new NoSqlToSqlController();

    @Test
    void profilesSampleAndBuildsNormalizationPlan() {
        var profile = controller.profile(new NoSqlToSqlController.ProfileRequest(
            "mongodb", "app", "events",
            List.of(Map.of("_id", "e1", "name", "signup", "count", 3)),
            100));
        assertTrue(profile.completeScan());
        assertEquals(1L, profile.documentsScanned());

        var plan = controller.normalizePlan(new NoSqlToSqlController.PlanRequest(
            profile, "public", "events", Strategy.JSON_COLUMN, true));
        assertEquals(1, plan.tables().size());
        assertTrue(plan.tables().get(0).hasColumn("source_id"));
        assertTrue(plan.tables().get(0).hasColumn("overflow_json"));
    }
}
