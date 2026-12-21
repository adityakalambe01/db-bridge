package com.innodaredevil.dbbridge.engine.nosql2sql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DocumentProfileSnapshotTest {
    @Test
    void capturesRestoresAndDetectsTampering() {
        DocumentShapeProfile profile = DocumentShapeProfiler.profile(
            "mongodb", "app", "events",
            List.of(Map.of("_id", "e1", "score", 10)), 100);
        DocumentProfileSnapshot snap = DocumentProfileSnapshot.capture(profile);
        assertEquals(profile, snap.restore());

        DocumentProfileSnapshot tampered = new DocumentProfileSnapshot(
            snap.version(), snap.profileJson().replace("events", "other"), snap.sha256());
        assertThrows(IllegalArgumentException.class, tampered::restore);
    }
}
