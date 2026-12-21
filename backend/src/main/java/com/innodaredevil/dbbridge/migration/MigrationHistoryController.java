package com.innodaredevil.dbbridge.migration;

import com.innodaredevil.dbbridge.migration.MigrationHistoryDtos.MigrationReportResponse;
import com.innodaredevil.dbbridge.migration.MigrationHistoryDtos.MigrationSummaryResponse;
import java.security.Principal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/migrations")
public class MigrationHistoryController {
    private final MigrationHistoryService historyService;

    public MigrationHistoryController(MigrationHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping("/summary")
    public MigrationSummaryResponse getSummary(
        Principal principal,
        @RequestParam(value = "status", required = false) MigrationJobStatus status,
        @RequestParam(value = "from", required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
        @RequestParam(value = "to", required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
        @RequestParam(value = "query", required = false) String query
    ) {
        return historyService.summarize(principal, status, from, to, query);
    }

    @GetMapping("/jobs/{id}/report")
    public ResponseEntity<?> getReport(
        Principal principal,
        @PathVariable("id") UUID id,
        @RequestParam(value = "format", defaultValue = "json") String format
    ) {
        MigrationReportResponse report = historyService.buildReport(principal, id);
        if ("csv".equalsIgnoreCase(format)) {
            String csv = historyService.formatReportCsv(report);
            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"migration-" + id + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
        }
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"migration-" + id + ".json\"")
            .contentType(MediaType.APPLICATION_JSON)
            .body(report);
    }
}
