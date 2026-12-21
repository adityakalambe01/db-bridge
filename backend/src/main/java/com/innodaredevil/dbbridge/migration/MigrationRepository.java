package com.innodaredevil.dbbridge.migration;

import com.innodaredevil.dbbridge.migration.MigrationDtos.DefinitionResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.EventResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Owner-scoped JDBC repository for migration definitions, job lifecycle state,
 * and append-oriented redacted audit events.
 */
@Repository
public class MigrationRepository {
    private final JdbcTemplate jdbc;

    public MigrationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertDefinition(
        UUID id,
        String owner,
        String displayName,
        UUID sourceProfileId,
        UUID targetProfileId,
        UUID sourceSnapshotId,
        UUID targetSnapshotId,
        int mappingRevision,
        String configJson,
        Instant now
    ) {
        jdbc.update(
            """
            INSERT INTO migration_definitions (
                id, owner_name, display_name, source_profile_id, target_profile_id,
                source_snapshot_id, target_snapshot_id, mapping_revision, config_json,
                created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            id, owner, displayName, sourceProfileId, targetProfileId,
            sourceSnapshotId, targetSnapshotId, mappingRevision, configJson,
            Timestamp.from(now), Timestamp.from(now));
    }

    public List<DefinitionResponse> listDefinitions(String owner) {
        return jdbc.query(
            """
            SELECT id, display_name, source_profile_id, target_profile_id,
                   source_snapshot_id, target_snapshot_id, mapping_revision, config_json,
                   created_at, updated_at
            FROM migration_definitions
            WHERE owner_name = ?
            ORDER BY created_at DESC
            """,
            this::mapDefinition, owner);
    }

    public Optional<DefinitionResponse> findDefinition(String owner, UUID id) {
        return jdbc.query(
            """
            SELECT id, display_name, source_profile_id, target_profile_id,
                   source_snapshot_id, target_snapshot_id, mapping_revision, config_json,
                   created_at, updated_at
            FROM migration_definitions
            WHERE owner_name = ? AND id = ?
            """,
            this::mapDefinition, owner, id).stream().findFirst();
    }

    public void insertJob(JobResponse job, String owner) {
        jdbc.update(
            """
            INSERT INTO migration_jobs (
                id, definition_id, owner_name, status, dry_run, mapping_revision,
                source_profile_id, target_profile_id, source_snapshot_id, target_snapshot_id,
                total_records, processed_records, succeeded_records, skipped_records, failed_records,
                validation_status, error_code, error_message, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            job.id(), job.definitionId(), owner, job.status().name(), job.dryRun(),
            job.mappingRevision(), job.sourceProfileId(), job.targetProfileId(),
            job.sourceSnapshotId(), job.targetSnapshotId(), job.totalRecords(),
            job.processedRecords(), job.succeededRecords(), job.skippedRecords(),
            job.failedRecords(), job.validationStatus(), job.errorCode(), job.errorMessage(),
            Timestamp.from(job.createdAt()));
    }

    public List<JobResponse> listJobs(String owner) {
        return jdbc.query(
            """
            SELECT * FROM migration_jobs
            WHERE owner_name = ?
            ORDER BY created_at DESC
            """,
            this::mapJob, owner);
    }

    public Optional<JobResponse> findJob(String owner, UUID id) {
        return jdbc.query(
            "SELECT * FROM migration_jobs WHERE owner_name = ? AND id = ?",
            this::mapJob, owner, id).stream().findFirst();
    }

    public void updateJobState(JobResponse job, String owner) {
        jdbc.update(
            """
            UPDATE migration_jobs
            SET status = ?, total_records = ?, processed_records = ?, succeeded_records = ?,
                skipped_records = ?, failed_records = ?, validation_status = ?, error_code = ?,
                error_message = ?, queued_at = ?, started_at = ?, validation_started_at = ?,
                completed_at = ?, duration_millis = ?
            WHERE id = ? AND owner_name = ?
            """,
            job.status().name(), job.totalRecords(), job.processedRecords(), job.succeededRecords(),
            job.skippedRecords(), job.failedRecords(), job.validationStatus(), job.errorCode(),
            job.errorMessage(), toTs(job.queuedAt()), toTs(job.startedAt()),
            toTs(job.validationStartedAt()), toTs(job.completedAt()), job.durationMillis(),
            job.id(), owner);
    }

    public int deleteJob(String owner, UUID id) {
        return jdbc.update("DELETE FROM migration_jobs WHERE owner_name = ? AND id = ?", owner, id);
    }

    public void appendEvent(
        UUID jobId,
        String owner,
        String eventType,
        String fromStatus,
        String toStatus,
        String errorCode,
        String message,
        Instant occurredAt
    ) {
        jdbc.update(
            """
            INSERT INTO migration_events (
                id, job_id, owner_name, event_type, from_status, to_status,
                error_code, message, occurred_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            UUID.randomUUID(), jobId, owner, eventType, fromStatus, toStatus,
            errorCode, message, Timestamp.from(occurredAt));
    }

    public List<EventResponse> listEvents(String owner, UUID jobId) {
        return jdbc.query(
            """
            SELECT id, job_id, event_type, from_status, to_status, error_code, message, occurred_at
            FROM migration_events
            WHERE owner_name = ? AND job_id = ?
            ORDER BY occurred_at ASC
            """,
            (rs, rowNum) -> new EventResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("job_id", UUID.class),
                rs.getString("event_type"),
                rs.getString("from_status"),
                rs.getString("to_status"),
                rs.getString("error_code"),
                rs.getString("message"),
                rs.getTimestamp("occurred_at").toInstant()),
            owner, jobId);
    }

    private DefinitionResponse mapDefinition(ResultSet rs, int rowNum) throws SQLException {
        return new DefinitionResponse(
            rs.getObject("id", UUID.class),
            rs.getString("display_name"),
            rs.getObject("source_profile_id", UUID.class),
            rs.getObject("target_profile_id", UUID.class),
            rs.getObject("source_snapshot_id", UUID.class),
            rs.getObject("target_snapshot_id", UUID.class),
            rs.getInt("mapping_revision"),
            rs.getString("config_json"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant());
    }

    private JobResponse mapJob(ResultSet rs, int rowNum) throws SQLException {
        long rawTotal = rs.getLong("total_records");
        Long total = rs.wasNull() ? null : rawTotal;
        long rawDuration = rs.getLong("duration_millis");
        Long duration = rs.wasNull() ? null : rawDuration;
        return new JobResponse(
            rs.getObject("id", UUID.class),
            rs.getObject("definition_id", UUID.class),
            MigrationJobStatus.valueOf(rs.getString("status")),
            rs.getBoolean("dry_run"),
            rs.getInt("mapping_revision"),
            rs.getObject("source_profile_id", UUID.class),
            rs.getObject("target_profile_id", UUID.class),
            rs.getObject("source_snapshot_id", UUID.class),
            rs.getObject("target_snapshot_id", UUID.class),
            total,
            rs.getLong("processed_records"),
            rs.getLong("succeeded_records"),
            rs.getLong("skipped_records"),
            rs.getLong("failed_records"),
            rs.getString("validation_status"),
            rs.getString("error_code"),
            rs.getString("error_message"),
            rs.getTimestamp("created_at").toInstant(),
            fromTs(rs.getTimestamp("queued_at")),
            fromTs(rs.getTimestamp("started_at")),
            fromTs(rs.getTimestamp("validation_started_at")),
            fromTs(rs.getTimestamp("completed_at")),
            duration);
    }

    private static Timestamp toTs(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }

    private static Instant fromTs(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
