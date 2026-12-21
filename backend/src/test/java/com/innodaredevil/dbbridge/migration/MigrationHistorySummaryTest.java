package com.innodaredevil.dbbridge.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateDefinitionRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateJobRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.DefinitionResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.ProgressUpdateRequest;
import com.innodaredevil.dbbridge.migration.MigrationHistoryDtos.MigrationReportResponse;
import com.innodaredevil.dbbridge.migration.MigrationHistoryDtos.MigrationSummaryResponse;
import java.security.Principal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class MigrationHistorySummaryTest {
    @Autowired
    private MigrationLifecycleService lifecycle;

    @Autowired
    private MigrationHistoryService history;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void summarizesJobsWithFiltersAndExportsRedactedCsv() {
        String owner = "summary-" + UUID.randomUUID();
        String other = "other-" + UUID.randomUUID();
        Principal user = () -> owner;
        Principal intruder = () -> other;
        UUID src = insertProfile(owner, "src");
        UUID tgt = insertProfile(owner, "tgt");

        DefinitionResponse def = lifecycle.createDefinition(
            user, new CreateDefinitionRequest("summary-sync", src, tgt, null, null, 1, "{}"));
        JobResponse done = lifecycle.createJob(user, new CreateJobRequest(def.id(), false, 100L));
        lifecycle.transition(user, done.id(), MigrationJobStatus.QUEUED, null, "Queued");
        lifecycle.transition(user, done.id(), MigrationJobStatus.RUNNING, null, "Started password=topsecret");
        lifecycle.recordProgress(user, done.id(), new ProgressUpdateRequest(100L, 100, 95, 3, 2, 20L));
        lifecycle.transition(user, done.id(), MigrationJobStatus.VALIDATING, null, "Validating");
        lifecycle.transition(user, done.id(), MigrationJobStatus.COMPLETED_WITH_WARNINGS, null, "Finished");

        JobResponse cancelled = lifecycle.createJob(user, new CreateJobRequest(def.id(), true, 10L));
        lifecycle.transition(user, cancelled.id(), MigrationJobStatus.CANCELLED, null, "Cancelled");

        MigrationSummaryResponse all = history.summarize(user, null, null, null, null);
        assertEquals(2, all.totalJobs());
        assertEquals(1L, all.byStatus().get("COMPLETED_WITH_WARNINGS"));
        assertEquals(1L, all.byStatus().get("CANCELLED"));
        assertEquals(100L, all.totalProcessedRecords());
        assertEquals(95L, all.totalSucceededRecords());
        assertEquals(3L, all.totalSkippedRecords());
        assertEquals(2L, all.totalFailedRecords());
        assertNotNull(all.averageDurationMillis());

        MigrationSummaryResponse onlyDone = history.summarize(
            user, MigrationJobStatus.COMPLETED_WITH_WARNINGS, null, null, done.id().toString());
        assertEquals(1, onlyDone.totalJobs());

        assertThrows(ResponseStatusException.class, () -> history.summarize(
            user, null, Instant.parse("2026-01-02T00:00:00Z"),
            Instant.parse("2026-01-01T00:00:00Z"), null));

        assertThrows(ResponseStatusException.class, () -> history.buildReport(intruder, done.id()));

        MigrationReportResponse report = history.buildReport(user, done.id());
        String csv = history.formatReportCsv(report);
        assertTrue(csv.startsWith("jobId,status,dryRun,processed,succeeded,skipped,failed,elapsedMillis,"));
        assertTrue(csv.contains(done.id().toString()));
        assertFalse(csv.contains("topsecret"));
    }

    private UUID insertProfile(String owner, String name) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbc.update(
            """
            INSERT INTO connection_profiles (
                id, owner_name, display_name, connector_id, options_json,
                secret_reference, timeout_seconds, created_at, updated_at
            ) VALUES (?, ?, ?, 'postgresql', '{}', 'ref-1', 10, ?, ?)
            """,
            id, owner, name, Timestamp.from(now), Timestamp.from(now));
        return id;
    }
}
