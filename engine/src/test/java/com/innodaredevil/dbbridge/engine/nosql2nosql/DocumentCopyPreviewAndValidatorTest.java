package com.innodaredevil.dbbridge.engine.nosql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollectionCopyRule;
import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollisionPolicy;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Test;

class DocumentCopyPreviewAndValidatorTest {
    @Test
    void buildsPreviewWithSkippedMetadataAndConsistencyWarning() {
        DocumentCopyConfig config = new DocumentCopyConfig(
            1, "src", "dst",
            List.of(
                new CollectionCopyRule("orders", "orders_v2", true, "{\"active\":true}"),
                new CollectionCopyRule("tmp", "tmp", false, null)),
            CollisionPolicy.UPSERT, true, false, false, 250);

        DocumentCopyPreview preview = DocumentCopyPreview.build(config);
        assertEquals(1, preview.targets().size());
        assertTrue(preview.targets().get(0).filtered());
        assertEquals(List.of("validators", "collectionOptions"), preview.skippedMetadata());
        assertTrue(preview.warnings().stream().anyMatch(w -> w.contains("weak point-in-time")));
    }

    @Test
    void validatesMatchingAndMismatchedFieldHashes() {
        List<Document> src = List.of(
            new Document("_id", "1").append("name", "a"),
            new Document("_id", "2").append("name", "b"));
        List<Document> okDst = List.of(
            new Document("_id", "1").append("name", "a"),
            new Document("_id", "2").append("name", "b"));
        assertTrue(DocumentCopyValidator.validate(src, okDst, List.of("name")).passed());

        List<Document> badDst = List.of(new Document("_id", "1").append("name", "CHANGED"));
        var res = DocumentCopyValidator.validate(src, badDst, List.of("name"));
        assertFalse(res.passed());
        assertEquals(1L, res.missingIds());
        assertEquals(1L, res.mismatchedHashes());
    }
}
