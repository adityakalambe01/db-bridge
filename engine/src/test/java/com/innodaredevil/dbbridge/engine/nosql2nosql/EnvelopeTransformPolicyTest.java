package com.innodaredevil.dbbridge.engine.nosql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.nosql2nosql.EnvelopeTransformPolicy.FieldRule;
import com.innodaredevil.dbbridge.engine.nosql2nosql.EnvelopeTransformPolicy.SourceOnlyPolicy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EnvelopeTransformPolicyTest {
    @Test
    void renamesNestsExcludesRemapsIdAndAppliesTargetDefaults() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("full_name", "Ada");
        payload.put("secret", "hide");
        payload.put("optional", null);
        payload.put("extra", 7);

        NonRelationalEnvelope src = new NonRelationalEnvelope(
            1, "mongodb", ConnectorFamily.DOCUMENT, "app", "users", "42",
            payload, Map.of(), null, null, null, null);

        EnvelopeTransformPolicy policy = new EnvelopeTransformPolicy(
            List.of(
                new FieldRule("full_name", "profile.name", true),
                new FieldRule("optional", "profile.optional", true),
                new FieldRule("secret", null, false)),
            SourceOnlyPolicy.KEEP_ALL,
            "v2:",
            Map.of("schemaVer", 2));

        var out = policy.apply(src);
        assertEquals("v2:42", out.envelope().recordId());
        assertEquals(List.of("secret"), out.excludedFields());
        assertEquals(List.of("extra"), out.preservedUnmappedFields());
        assertFalse(out.envelope().payload().containsKey("secret"));
        assertEquals(2, out.envelope().payload().get("schemaVer"));
        @SuppressWarnings("unchecked")
        Map<String, Object> profile = (Map<String, Object>) out.envelope().payload().get("profile");
        assertEquals("Ada", profile.get("name"));
        assertTrue(profile.containsKey("optional"));
    }

    @Test
    void failUnmappedRejectsSourceOnlyFields() {
        NonRelationalEnvelope src = new NonRelationalEnvelope(
            1, "mongodb", ConnectorFamily.DOCUMENT, "app", "users", "1",
            Map.of("known", "ok", "surprise", "oops"), Map.of(), null, null, null, null);
        EnvelopeTransformPolicy strict = new EnvelopeTransformPolicy(
            List.of(new FieldRule("known", "known", true)),
            SourceOnlyPolicy.FAIL_UNMAPPED, null, Map.of());
        assertThrows(IllegalArgumentException.class, () -> strict.apply(src));
    }
}
