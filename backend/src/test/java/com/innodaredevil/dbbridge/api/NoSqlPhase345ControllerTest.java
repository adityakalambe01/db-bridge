package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator.DanglingEdgePolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator.GraphTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator.SearchPlanRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnScanGuard.WideScanRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class NoSqlPhase345ControllerTest {
    private final NoSqlPhase345Controller controller = new NoSqlPhase345Controller();

    @Test
    void servesAllPhase345ProfilesAndValidations() {
        assertEquals(12, controller.listGraph().size());
        assertEquals(6, controller.listWideColumn().size());
        assertEquals(10, controller.listSearch().size());
        assertEquals(HttpStatus.OK, controller.getGraph("neo4j").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.getGraph("unknown").getStatusCode());
        assertEquals(HttpStatus.OK, controller.getWideColumn("hbase").getStatusCode());
        assertEquals(HttpStatus.OK, controller.getSearch("elasticsearch").getStatusCode());

        assertTrue(controller.validateGraph(new GraphTransferRequest(
            "neo4j", 100, false, false, DanglingEdgePolicy.REJECT, true, true)).allowed());
        assertFalse(controller.validateWideScan(new WideScanRequest(
            "apache-ozone", true, false, 10, false, false)).allowed());
        assertFalse(controller.validateSearchPlan(new SearchPlanRequest(
            "elasticsearch", "opensearch", false, false, false, false)).allowed());
    }
}
