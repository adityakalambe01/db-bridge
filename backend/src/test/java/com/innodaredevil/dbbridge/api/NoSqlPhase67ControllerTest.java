package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator.TimeSeriesTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator.VectorTransferRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class NoSqlPhase67ControllerTest {
    private final NoSqlPhase67Controller controller = new NoSqlPhase67Controller();

    @Test
    void servesPhase67AndVectorProfilesAndValidations() {
        assertEquals(10, controller.listTimeSeries().size());
        assertEquals(10, controller.listMultiModel().size());
        assertEquals(6, controller.listVectorBacklog().size());
        assertEquals(HttpStatus.OK, controller.getTimeSeries("influxdb").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.getTimeSeries("unknown").getStatusCode());
        assertEquals(HttpStatus.OK, controller.getMultiModel("xtdb").getStatusCode());
        assertEquals(HttpStatus.OK, controller.getVectorBacklog("qdrant").getStatusCode());

        assertFalse(controller.validateTimeSeries(new TimeSeriesTransferRequest(
            "prometheus", "victoria-metrics", true, 100, true, true)).allowed());
        assertFalse(controller.validateVector(new VectorTransferRequest(
            "weaviate", "qdrant", 384, 384, "cosine", "cosine", false, true)).allowed());
        assertTrue(controller.validateVector(new VectorTransferRequest(
            "milvus", "qdrant", 384, 384, "cosine", "cosine", true, false)).allowed());
    }
}
