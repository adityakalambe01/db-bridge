package com.innodaredevil.dbbridge.engine.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NoSqlPairCompatibilityPlannerTest {
    private static final ConnectorCapabilities FULL = new ConnectorCapabilities(
        true, true, true, true, false, false, true, true, true, true);

    @Test
    void rejectsRemoteWriteOnlySourceAndEvaluationOnlyProfiles() {
        var promResult = NoSqlPairCompatibilityPlanner.evaluate(
            "prometheus", FULL, "victoria-metrics", FULL, Set.of());
        assertEquals(PairStatus.UNSUPPORTED, promResult.status());

        var ozoneResult = NoSqlPairCompatibilityPlanner.evaluate(
            "hbase", FULL, "apache-ozone", FULL, Set.of());
        assertEquals(PairStatus.UNSUPPORTED, ozoneResult.status());
    }

    @Test
    void rejectsIncompatibleModelFamilies() {
        var result = NoSqlPairCompatibilityPlanner.evaluate(
            "neo4j", FULL, "qdrant", FULL, Set.of());
        assertEquals(PairStatus.UNSUPPORTED, result.status());
        assertTrue(result.rationale().contains("GRAPH -> VECTOR"));
    }

    @Test
    void requiresTtlPolicyWhenSourcePreservesTtlAndTargetDoesNot() {
        var missingPolicy = NoSqlPairCompatibilityPlanner.evaluate(
            "aerospike", FULL, "rocksdb", FULL, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, missingPolicy.status());
        assertTrue(missingPolicy.requiredPolicies().contains("ttl_loss_policy"));

        var acknowledged = NoSqlPairCompatibilityPlanner.evaluate(
            "aerospike", FULL, "rocksdb", FULL,
            Set.of("ttl_loss_policy", "key_encoding_and_collision_policy"));
        assertEquals(PairStatus.SUPPORTED_WITH_RESTRICTIONS, acknowledged.status());
    }

    @Test
    void requiresVectorAndSearchAndGraphAndTimeSeriesPolicies() {
        var vec = NoSqlPairCompatibilityPlanner.evaluate("milvus", FULL, "qdrant", FULL, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, vec.status());
        assertTrue(vec.requiredPolicies().contains("vector_metric_and_dimension_policy"));

        var search = NoSqlPairCompatibilityPlanner.evaluate("elasticsearch", FULL, "opensearch", FULL, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, search.status());
        assertTrue(search.requiredPolicies().contains("reindex_and_analyzer_policy"));

        var graph = NoSqlPairCompatibilityPlanner.evaluate("neo4j", FULL, "memgraph", FULL, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, graph.status());
        assertTrue(graph.requiredPolicies().contains("edge_direction_and_dangling_ref_policy"));

        var ts = NoSqlPairCompatibilityPlanner.evaluate("influxdb", FULL, "greptimedb", FULL, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, ts.status());
        assertTrue(ts.requiredPolicies().contains("timestamp_precision_and_retention_policy"));
    }
}
