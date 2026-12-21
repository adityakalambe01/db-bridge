package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator.GraphTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator.GraphTransferValidationResult;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.Phase3GraphSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.Phase5SearchSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator.SearchPlanRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator.SearchPlanResult;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.Phase4WideColumnSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnScanGuard;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnScanGuard.WideScanRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnScanGuard.WideScanResult;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes Phase 08 Feature 02 graph, wide-column, and search/analytics
 * native semantics profiles and deterministic validation endpoints.
 */
@RestController
@RequestMapping("/api/v1/nosql/phase3-5")
public class NoSqlPhase345Controller {
    @GetMapping("/graph")
    public List<GraphProviderSemantics> listGraph() {
        return Phase3GraphSemantics.all();
    }

    @GetMapping("/graph/{id}")
    public ResponseEntity<GraphProviderSemantics> getGraph(@PathVariable String id) {
        return Phase3GraphSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/graph/validate")
    public GraphTransferValidationResult validateGraph(@RequestBody GraphTransferRequest request) {
        return GraphTransferValidator.validate(request);
    }

    @GetMapping("/wide-column")
    public List<WideColumnProviderSemantics> listWideColumn() {
        return Phase4WideColumnSemantics.all();
    }

    @GetMapping("/wide-column/{id}")
    public ResponseEntity<WideColumnProviderSemantics> getWideColumn(@PathVariable String id) {
        return Phase4WideColumnSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/wide-column/validate-scan")
    public WideScanResult validateWideScan(@RequestBody WideScanRequest request) {
        return WideColumnScanGuard.evaluate(request);
    }

    @GetMapping("/search")
    public List<SearchProviderSemantics> listSearch() {
        return Phase5SearchSemantics.all();
    }

    @GetMapping("/search/{id}")
    public ResponseEntity<SearchProviderSemantics> getSearch(@PathVariable String id) {
        return Phase5SearchSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/search/validate-plan")
    public SearchPlanResult validateSearchPlan(@RequestBody SearchPlanRequest request) {
        return SearchIndexPlanValidator.validate(request);
    }
}
