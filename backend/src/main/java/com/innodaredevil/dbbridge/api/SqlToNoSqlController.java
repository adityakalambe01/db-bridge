package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingPreview;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentValidationReport;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes SQL-to-NoSQL mapping preview and schema-compatibility checks without writing data.
 */
@RestController
@RequestMapping("/api/v1/sql-to-nosql")
public class SqlToNoSqlController {
    public record PreviewRequest(
        RelationalSchema schema,
        DocumentMappingSpec mapping
    ) {}

    @PostMapping("/preview")
    public DocumentMappingPreview preview(@RequestBody PreviewRequest request) {
        if (request == null || request.schema() == null || request.mapping() == null) {
            throw new IllegalArgumentException("Both schema and mapping are required");
        }
        return DocumentMappingPreview.build(request.schema(), request.mapping());
    }

    @PostMapping("/validation-report")
    public ResponseEntity<?> exportReport(
        @RequestBody DocumentValidationReport report,
        @RequestParam(defaultValue = "json") String format
    ) {
        if (report == null) {
            throw new IllegalArgumentException("report is required");
        }
        if ("csv".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(report.toBoundedCsv(DocumentValidationReport.DEFAULT_MAX_EXPORT_CHARS));
        }
        return ResponseEntity.ok(report);
    }
}
