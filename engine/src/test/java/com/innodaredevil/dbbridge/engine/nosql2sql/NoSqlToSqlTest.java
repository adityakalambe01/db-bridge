package com.innodaredevil.dbbridge.engine.nosql2sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.nosql2sql.NormalizationPlanner.Strategy;
import com.innodaredevil.dbbridge.engine.nosql2sql.ShapeEvolutionGuard.UnknownFieldPolicy;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NoSqlToSqlTest {
    @Test
    void profilesHeterogeneousDocumentsAndDistinguishesAbsentVsNull() {
        Map<String, Object> d1 = new HashMap<>();
        d1.put("_id", "1");
        d1.put("score", 10);
        d1.put("note", null);
        d1.put("tags", List.of("a", "b"));

        Map<String, Object> d2 = new HashMap<>();
        d2.put("_id", "2");
        d2.put("score", new BigDecimal("12.5"));
        d2.put("nested", Map.of("city", "NYC"));

        var profile = DocumentShapeProfiler.profile("mongodb", "app", "items", List.of(d1, d2), 10);
        assertTrue(profile.completeScan());
        assertFalse(profile.approximate());
        assertEquals(2L, profile.documentsScanned());
        assertEquals(1L, profile.fields().get("note").nullCount());
        assertEquals(1L, profile.fields().get("note").absentCount());
        assertEquals(Set.of("decimal", "int32"), profile.fields().get("score").observedTypes());
        assertTrue(profile.mixedTypePaths().contains("score"));
    }

    @Test
    void marksSampledProfileAsApproximate() {
        List<Map<String, Object>> docs = List.of(
            Map.of("_id", "1", "a", 1),
            Map.of("_id", "2", "a", 2),
            Map.of("_id", "3", "a", 3));
        var profile = DocumentShapeProfiler.profile("mongodb", "app", "items", docs, 2);
        assertFalse(profile.completeScan());
        assertTrue(profile.approximate());
        assertEquals(2L, profile.documentsScanned());
        assertFalse(profile.warnings().isEmpty());
    }

    @Test
    void inferenceLatticeWidensConservativelyWithoutNarrowing() {
        assertEquals(LogicalType.BIG_INT, TypeInferenceLattice.infer(Set.of("int32", "int64")).inferredType());
        assertEquals(LogicalType.DECIMAL, TypeInferenceLattice.infer(Set.of("int64", "decimal")).inferredType());
        var conflict = TypeInferenceLattice.infer(Set.of("int32", "string"));
        assertTrue(conflict.needsUserDecision());
        var nullOnly = TypeInferenceLattice.infer(Set.of("null"));
        assertTrue(nullOnly.needsUserDecision());
    }

    @Test
    void shapeEvolutionGuardFlagsUnseenPathsAndTypeDrift() {
        var profile = DocumentShapeProfiler.profile(
            "mongodb", "app", "users", List.of(Map.of("_id", "1", "age", 30)), 10);
        var check = ShapeEvolutionGuard.check(
            profile, Map.of("_id", "2", "age", "thirty", "extra", true), UnknownFieldPolicy.QUARANTINE_RECORD);
        assertFalse(check.conforming());
        assertEquals(List.of("extra"), check.unseenPaths());
        assertEquals(1, check.typeDrifts().size());
        assertEquals(UnknownFieldPolicy.QUARANTINE_RECORD, check.appliedPolicy());
    }

    @Test
    void normalizationPlannerCreatesChildTableAndOverflowColumn() {
        var profile = DocumentShapeProfiler.profile(
            "mongodb", "app", "orders",
            List.of(Map.of("_id", "o1", "total", 100, "tags", List.of("vip", "fast"))), 10);
        var plan = NormalizationPlanner.plan(profile, "public", "orders", Strategy.CHILD_TABLE, true);
        assertEquals(2, plan.tables().size());
        assertEquals("orders", plan.tables().get(0).name());
        assertTrue(plan.tables().get(0).hasColumn("source_id"));
        assertTrue(plan.tables().get(0).hasColumn("overflow_json"));
        assertEquals("orders_tags", plan.tables().get(1).name());
    }
}
