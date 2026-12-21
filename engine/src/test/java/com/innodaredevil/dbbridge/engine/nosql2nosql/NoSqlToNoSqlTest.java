package com.innodaredevil.dbbridge.engine.nosql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollectionCopyRule;
import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollisionPolicy;
import com.innodaredevil.dbbridge.engine.nosql2nosql.NoSqlPairCompatibilityPlanner.CompatibilityStatus;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NoSqlToNoSqlTest {
    private static final ConnectorCapabilities RW = new ConnectorCapabilities(
        true, true, true, true, false, false, false, true, false, false);
    private static final ConnectorCapabilities READ_ONLY = new ConnectorCapabilities(
        true, true, true, false, false, false, false, false, false, false);

    @Test
    void envelopePreservesExplicitNullsAndSeparatesVendorMetadata() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("name", "alpha");
        payload.put("optional", null);
        NonRelationalEnvelope env = new NonRelationalEnvelope(
            1, "couchdb", ConnectorFamily.DOCUMENT, "db", "users", "u1",
            payload, Map.of("source", "prod", "vendor.rev", "1-abc"),
            60L, "1-abc", null, null);
        assertTrue(env.payload().containsKey("optional"));
        assertEquals(List.of("source"), env.portableMetadataKeys());
        assertEquals(List.of("vendor.rev"), env.providerSpecificMetadataKeys());
    }

    @Test
    void documentCopyConfigRejectsTargetCollisionsAndReportsSkippedMetadata() {
        assertThrows(IllegalArgumentException.class, () -> new DocumentCopyConfig(
            1, "src", "dst",
            List.of(
                new CollectionCopyRule("a", "same", true, null),
                new CollectionCopyRule("b", "same", true, null)),
            CollisionPolicy.UPSERT, true, false, false, 100));

        DocumentCopyConfig valid = new DocumentCopyConfig(
            1, "src", "dst",
            List.of(new CollectionCopyRule("users", "users", true, null)),
            CollisionPolicy.UPSERT, true, false, false, 500);
        assertEquals(List.of("validators", "collectionOptions"), valid.skippedSourceOnlyMetadata());
    }

    @Test
    void compatibilityPlannerRequiresExplicitPoliciesForCrossFamilyPairs() {
        var readOnlyResult = NoSqlPairCompatibilityPlanner.evaluate(
            ConnectorFamily.DOCUMENT, RW, ConnectorFamily.DOCUMENT, READ_ONLY, Set.of());
        assertEquals(CompatibilityStatus.UNSUPPORTED, readOnlyResult.status());

        var missingKv = NoSqlPairCompatibilityPlanner.evaluate(
            ConnectorFamily.DOCUMENT, RW, ConnectorFamily.KEY_VALUE, RW, Set.of("key_encoding"));
        assertEquals(CompatibilityStatus.NEEDS_USER_DECISION, missingKv.status());
        assertTrue(missingKv.requiredPolicies().contains("ttl_policy"));

        var readyKv = NoSqlPairCompatibilityPlanner.evaluate(
            ConnectorFamily.DOCUMENT, RW, ConnectorFamily.KEY_VALUE, RW,
            Set.of("key_encoding", "ttl_policy", "collision_policy"));
        assertEquals(CompatibilityStatus.RESTRICTED, readyKv.status());
        assertFalseWarningCheck(readyKv.lossWarnings());
    }

    private static void assertFalseWarningCheck(List<String> warnings) {
        assertTrue(!warnings.isEmpty());
    }
}
