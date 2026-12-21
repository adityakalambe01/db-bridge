package com.innodaredevil.dbbridge.migration;

import com.innodaredevil.dbbridge.migration.MigrationDtos.EventResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.TimingResponse;
import com.innodaredevil.dbbridge.migration.MigrationHistoryDtos.MigrationReportResponse;
import com.innodaredevil.dbbridge.migration.MigrationHistoryDtos.MigrationSummaryResponse;
import java.security.Principal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Computes owner-scoped migration history aggregates and redacted JSON/CSV reports.
 */
@Service
public class MigrationHistoryService {
    private final MigrationLifecycleService lifecycle;

    public MigrationHistoryService(MigrationLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    public MigrationSummaryResponse summarize(
        Principal principal,
        MigrationJobStatus status,
        Instant from,
        Instant to,
        String query
    ) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "'from' timestamp must not be after 'to'");
        }
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<JobResponse> matched = lifecycle.listJobs(principal).stream()
            .filter(job -> status == null || job.status() == status)
            .filter(job -> from == null || !job.createdAt().isBefore(from))
            .filter(job -> to == null || !job.createdAt().isAfter(to))
            .filter(job -> needle.isEmpty()
                || job.id().toString().toLowerCase(Locale.ROOT).contains(needle)
                || job.definitionId().toString().toLowerCase(Locale.ROOT).contains(needle)
                || job.status().name().toLowerCase(Locale.ROOT).contains(needle))
            .toList();

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (MigrationJobStatus value : MigrationJobStatus.values()) {
            byStatus.put(value.name(), 0L);
        }
        long processed = 0L;
        long succeeded = 0L;
        long skipped = 0L;
        long failed = 0L;
        long totalDuration = 0L;
        long timedJobs = 0L;

        for (JobResponse job : matched) {
            byStatus.merge(job.status().name(), 1L, Long::sum);
            processed += job.processedRecords();
            succeeded += job.succeededRecords();
            skipped += job.skippedRecords();
            failed += job.failedRecords();
            if (job.durationMillis() != null) {
                totalDuration += job.durationMillis();
                timedJobs++;
            }
        }
        Long averageDuration = timedJobs == 0L ? null : totalDuration / timedJobs;
        return new MigrationSummaryResponse(
            matched.size(), byStatus, processed, succeeded, skipped, failed,
            totalDuration, averageDuration, Instant.now());
    }

    public MigrationReportResponse buildReport(Principal principal, UUID jobId) {
        JobResponse job = lifecycle.getJob(principal, jobId);
        TimingResponse timing = lifecycle.getTiming(principal, jobId, null);
        List<EventResponse> events = lifecycle.listEvents(principal, jobId);
        return new MigrationReportResponse(job, timing, events, Instant.now());
    }

    public String formatReportCsv(MigrationReportResponse report) {
        StringBuilder csv = new StringBuilder();
        csv.append("jobId,status,dryRun,processed,succeeded,skipped,failed,elapsedMillis,eventType,fromStatus,toStatus,errorCode,message,occurredAt\n");
        JobResponse job = report.job();
        TimingResponse timing = report.timing();
        if (report.events().isEmpty()) {
            appendRow(csv, job, timing, null);
        } else {
            for (EventResponse event : report.events()) {
                appendRow(csv, job, timing, event);
            }
        }
        return csv.toString();
    }

    private void appendRow(
        StringBuilder csv,
        JobResponse job,
        TimingResponse timing,
        EventResponse event
    ) {
        csv.append(escape(job.id().toString())).append(',')
            .append(escape(job.status().name())).append(',')
            .append(job.dryRun()).append(',')
            .append(job.processedRecords()).append(',')
            .append(job.succeededRecords()).append(',')
            .append(job.skippedRecords()).append(',')
            .append(job.failedRecords()).append(',')
            .append(timing.elapsedMillis()).append(',')
            .append(escape(event == null ? "" : event.eventType())).append(',')
            .append(escape(event == null ? "" : event.fromStatus())).append(',')
            .append(escape(event == null ? "" : event.toStatus())).append(',')
            .append(escape(event == null ? "" : event.errorCode())).append(',')
            .append(escape(event == null ? "" : MigrationLifecycleService.redact(event.message()))).append(',')
            .append(escape(event == null ? "" : event.occurredAt().toString()))
            .append('\n');
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = value.replace("\"", "\"\"");
        if (sanitized.contains(",") || sanitized.contains("\"")
            || sanitized.contains("\n") || sanitized.contains("\r")) {
            return "\"" + sanitized + "\"";
        }
        return sanitized;
    }
}
