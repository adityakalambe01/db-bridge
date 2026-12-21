package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator.DocumentValidationRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator.DocumentValidationResult;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.Phase2DocumentSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueProviderSemantics;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.KvScanValidationRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.KeyValueScanPolicy.KvScanValidationResult;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv.Phase2KeyValueSemantics;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes Phase 08 Feature 01 native document and key-value provider semantics
 * and deterministic envelope/scan validation endpoints.
 */
@RestController
@RequestMapping("/api/v1/nosql/phase2")
public class NoSqlPhase2Controller {
    @GetMapping("/document")
    public List<DocumentProviderSemantics> listDocumentSemantics() {
        return Phase2DocumentSemantics.all();
    }

    @GetMapping("/document/{id}")
    public ResponseEntity<DocumentProviderSemantics> getDocumentSemantics(@PathVariable String id) {
        return Phase2DocumentSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/document/validate")
    public DocumentValidationResult validateDocument(@RequestBody DocumentValidationRequest request) {
        return DocumentEnvelopeValidator.validate(request);
    }

    @GetMapping("/key-value")
    public List<KeyValueProviderSemantics> listKeyValueSemantics() {
        return Phase2KeyValueSemantics.all();
    }

    @GetMapping("/key-value/{id}")
    public ResponseEntity<KeyValueProviderSemantics> getKeyValueSemantics(@PathVariable String id) {
        return Phase2KeyValueSemantics.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/key-value/validate-scan")
    public KvScanValidationResult validateKeyValueScan(@RequestBody KvScanValidationRequest request) {
        return KeyValueScanPolicy.validate(request);
    }
}
