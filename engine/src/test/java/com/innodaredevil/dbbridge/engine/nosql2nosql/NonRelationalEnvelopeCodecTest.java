package com.innodaredevil.dbbridge.engine.nosql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.nosql2nosql.NonRelationalEnvelope.GraphMeta;
import com.innodaredevil.dbbridge.engine.nosql2nosql.NonRelationalEnvelope.VectorMeta;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NonRelationalEnvelopeCodecTest {
    @Test
    void roundTripsEnvelopeWithNullsVectorGraphAndVendorMetadata() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("title", "doc");
        payload.put("optional", null);
        NonRelationalEnvelope original = new NonRelationalEnvelope(
            1, "mongodb", ConnectorFamily.DOCUMENT, "app", "items", "item-1",
            payload, Map.of("portable.origin", "prod", "vendor.rev", "3-xyz"),
            120L, "3-xyz",
            new VectorMeta(3, "cosine"),
            new GraphMeta("edge", List.of("LINKS_TO"), "v1", "v2"));

        String json = NonRelationalEnvelopeCodec.toJson(original);
        NonRelationalEnvelope restored = NonRelationalEnvelopeCodec.fromJson(json);

        assertEquals(original.recordId(), restored.recordId());
        assertEquals(original.ttlSeconds(), restored.ttlSeconds());
        assertEquals(original.revision(), restored.revision());
        assertEquals(original.vectorMeta(), restored.vectorMeta());
        assertEquals(original.graphMeta(), restored.graphMeta());
        assertTrue(restored.payload().containsKey("optional"));
        assertEquals(List.of("portable.origin"), restored.portableMetadataKeys());
        assertEquals(List.of("vendor.rev"), restored.providerSpecificMetadataKeys());
    }
}
