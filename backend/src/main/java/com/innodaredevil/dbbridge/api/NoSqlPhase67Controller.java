package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.nosqlp67.multi.MultiModelProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.multi.Phase7MultiModelSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.Phase6TimeSeriesSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator.TimeSeriesTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator.TimeSeriesTransferResult;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorBacklogSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator.VectorTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator.VectorTransferResult;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes Phase 08 Feature 03 time-series, multi-model, and vector-backlog
 * semantics profiles and deterministic transfer validators.
 */
@RestController
@RequestMapping("/api/v1/nosql/phase6-7")
public class NoSqlPhase67Controller {
    @GetMapping("/time-series")
    public List<TimeSeriesProviderSemantics> listTimeSeries() {
        return Phase6TimeSeriesSemantics.all();
    }

    @GetMapping("/time-series/{id}")
    public ResponseEntity<TimeSeriesProviderSemantics> getTimeSeries(@PathVariable String id) {
        return Phase6TimeSeriesSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/time-series/validate")
    public TimeSeriesTransferResult validateTimeSeries(@RequestBody TimeSeriesTransferRequest request) {
        return TimeSeriesTransferValidator.validate(request);
    }

    @GetMapping("/multi-model")
    public List<MultiModelProviderSemantics> listMultiModel() {
        return Phase7MultiModelSemantics.all();
    }

    @GetMapping("/multi-model/{id}")
    public ResponseEntity<MultiModelProviderSemantics> getMultiModel(@PathVariable String id) {
        return Phase7MultiModelSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/vector-backlog")
    public List<VectorProviderSemantics> listVectorBacklog() {
        return VectorBacklogSemantics.all();
    }

    @GetMapping("/vector-backlog/{id}")
    public ResponseEntity<VectorProviderSemantics> getVectorBacklog(@PathVariable String id) {
        return VectorBacklogSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/vector-backlog/validate")
    public VectorTransferResult validateVector(@RequestBody VectorTransferRequest request) {
        return VectorTransferValidator.validate(request);
    }
}
