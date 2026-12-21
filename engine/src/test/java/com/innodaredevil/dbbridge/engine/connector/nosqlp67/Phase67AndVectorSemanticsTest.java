package com.innodaredevil.dbbridge.engine.connector.nosqlp67;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.nosqlp67.multi.Phase7MultiModelSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.Phase6TimeSeriesSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator.TimeSeriesTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorBacklogSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator.VectorTransferRequest;
import org.junit.jupiter.api.Test;

class Phase67AndVectorSemanticsTest {
    @Test
    void validatesTimeSeriesRemoteWritePrecisionAndRetention() {
        assertEquals(10, Phase6TimeSeriesSemantics.all().size());

        var promRead = TimeSeriesTransferValidator.validate(new TimeSeriesTransferRequest(
            "prometheus", "victoria-metrics", true, 500, true, true));
        assertFalse(promRead.allowed());

        var mismatch = TimeSeriesTransferValidator.validate(new TimeSeriesTransferRequest(
            "influxdb", "victoria-metrics", false, 0, false, false));
        assertFalse(mismatch.allowed());
        assertEquals(4, mismatch.errors().size());

        var ok = TimeSeriesTransferValidator.validate(new TimeSeriesTransferRequest(
            "influxdb", "greptimedb", true, 1000, true, true));
        assertTrue(ok.allowed());
    }

    @Test
    void publishesAllDistinctMultiModelProfiles() {
        assertEquals(10, Phase7MultiModelSemantics.all().size());
        assertTrue(Phase7MultiModelSemantics.findById("surrealdb").isPresent());
        assertTrue(Phase7MultiModelSemantics.findById("foundationdb").isPresent());
        assertTrue(Phase7MultiModelSemantics.findById("xtdb").isPresent());
        assertTrue(Phase7MultiModelSemantics.findById("terminusdb").isPresent());
    }

    @Test
    void blocksExternalEmbeddingRegenerationDimensionMismatchAndSparseLoss() {
        assertEquals(6, VectorBacklogSemantics.all().size());

        var bad = VectorTransferValidator.validate(new VectorTransferRequest(
            "milvus", "chroma", 1536, 768, "cosine", "l2", true, true));
        assertFalse(bad.allowed());
        assertEquals(4, bad.errors().size());

        var ok = VectorTransferValidator.validate(new VectorTransferRequest(
            "milvus", "qdrant", 1536, 1536, "cosine", "cosine", true, false));
        assertTrue(ok.allowed());
    }
}
