package com.innodaredevil.dbbridge.migration;

import com.innodaredevil.dbbridge.migration.MigrationDtos.EventResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.TimingResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * DTOs for server-backed migration history aggregates and downloadable reports.
 */
public final class MigrationHistoryDtos {
    private MigrationHistoryDtos() {
    }

    public record MigrationSummaryResponse(
        int totalJobs,
        Map<String, Long> byStatus,
        long totalProcessedRecords,
        long totalSucceededRecords,
        long totalSkippedRecords,
        long totalFailedRecords,
        long totalDurationMillis,
        Long averageDurationMillis,
        Instant generatedAt
    ) {
    }

    public record MigrationReportResponse(
        JobResponse job,
        TimingResponse timing,
        List<EventResponse> events,
        Instant generatedAt
    ) {
    }
}
