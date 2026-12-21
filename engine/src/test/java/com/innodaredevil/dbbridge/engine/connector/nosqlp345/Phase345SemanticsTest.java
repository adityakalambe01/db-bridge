package com.innodaredevil.dbbridge.engine.connector.nosqlp345;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator.DanglingEdgePolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator.GraphTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.Phase3GraphSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.Phase5SearchSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator.SearchPlanRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.Phase4WideColumnSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnScanGuard;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnScanGuard.WideScanRequest;
import org.junit.jupiter.api.Test;

class Phase345SemanticsTest {
    @Test
    void validatesGraphIdentityDirectionDanglingRefsAndMultiEdge() {
        assertEquals(12, Phase3GraphSemantics.all().size());

        var bad = GraphTransferValidator.validate(new GraphTransferRequest(
            "dgraph", 2000, true, true, null, false, true));
        assertFalse(bad.allowed());
        assertEquals(5, bad.errors().size());

        var ok = GraphTransferValidator.validate(new GraphTransferRequest(
            "neo4j", 500, false, true, DanglingEdgePolicy.QUARANTINE, true, true));
        assertTrue(ok.allowed());
        assertFalse(ok.warnings().isEmpty());
    }

    @Test
    void enforcesWideColumnPartitionScansVisibilityAndOzoneEval() {
        assertEquals(6, Phase4WideColumnSemantics.all().size());

        var ozone = WideColumnScanGuard.evaluate(new WideScanRequest(
            "apache-ozone", true, false, 100, false, false));
        assertFalse(ozone.allowed());

        var fullScan = WideColumnScanGuard.evaluate(new WideScanRequest(
            "hbase", false, false, 500, false, false));
        assertFalse(fullScan.allowed());

        var accumuloMissingVis = WideColumnScanGuard.evaluate(new WideScanRequest(
            "accumulo", true, false, 500, true, false));
        assertFalse(accumuloMissingVis.allowed());

        var ok = WideColumnScanGuard.evaluate(new WideScanRequest(
            "scylladb-wide", true, false, 500, false, false));
        assertTrue(ok.allowed());
    }

    @Test
    void validatesSearchMappingsReindexAliasesAndUnstoredFields() {
        assertEquals(10, Phase5SearchSemantics.all().size());

        var missing = SearchIndexPlanValidator.validate(new SearchPlanRequest(
            "elasticsearch", "vespa", false, false, true, true));
        assertFalse(missing.allowed());
        assertEquals(3, missing.errors().size());
        assertFalse(missing.warnings().isEmpty());

        var ok = SearchIndexPlanValidator.validate(new SearchPlanRequest(
            "elasticsearch", "opensearch", true, true, true, true));
        assertTrue(ok.allowed());
        assertFalse(ok.warnings().isEmpty());
    }
}
