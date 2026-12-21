package com.innodaredevil.dbbridge.migration;

import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateDefinitionRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateJobRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.DefinitionResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.EventResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.ProgressUpdateRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.TimingResponse;
import com.innodaredevil.dbbridge.migration.MigrationEtaEstimator.TimingSnapshot;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Transaction-safe lifecycle service that persists state updates before appending
 * redacted audit events, enforcing valid transitions and owner isolation.
 */
@Service
public class MigrationLifecycleService {
    private static final Pattern SECRET_PATTERN = Pattern.compile(
        "(?i)(password|passwd|secret|token|apikey|api_key)[\"']?\\s*[:=]\\s*\\S+|://[^/@\\s]+:[^/@\\s]+@");

    private final MigrationRepository repository;

    public MigrationLifecycleService(MigrationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public DefinitionResponse createDefinition(Principal principal, CreateDefinitionRequest req) {
        String owner = requireOwner(principal);
        if (req == null || req.displayName() == null || req.displayName().isBlank()) {
            throw badRequest("Display name is required");
        }
        if (req.sourceProfileId() == null || req.targetProfileId() == null) {
            throw badRequest("Source and target profile IDs are required");
        }
        int revision = req.mappingRevision() == null ? 1 : req.mappingRevision();
        if (revision < 1) {
            throw badRequest("Mapping revision must be >= 1");
        }
        String configJson = req.configJson() == null || req.configJson().isBlank()
            ? "{}" : req.configJson();
        if (SECRET_PATTERN.matcher(configJson).find()) {
            throw badRequest("Migration config snapshot must not contain credentials or secrets");
        }
        UUID id = UUID.randomUUID();
        Instant now = nowUtcMicros();
        repository.insertDefinition(
            id, owner, req.displayName().trim(), req.sourceProfileId(), req.targetProfileId(),
            req.sourceSnapshotId(), req.targetSnapshotId(), revision, configJson, now);
        return repository.findDefinition(owner, id)
            .orElseThrow(() -> new IllegalStateException("Created definition could not be loaded"));
    }

    public List<DefinitionResponse> listDefinitions(Principal principal) {
        return repository.listDefinitions(requireOwner(principal));
    }

    @Transactional
    public JobResponse createJob(Principal principal, CreateJobRequest req) {
        String owner = requireOwner(principal);
        if (req == null || req.definitionId() == null) {
            throw badRequest("definitionId is required");
        }
        DefinitionResponse def = repository.findDefinition(owner, req.definitionId())
            .orElseThrow(() -> notFound("Migration definition not found"));
        if (req.totalRecords() != null && req.totalRecords() < 0) {
            throw badRequest("totalRecords cannot be negative");
        }
        Instant now = nowUtcMicros();
        JobResponse job = new JobResponse(
            UUID.randomUUID(), def.id(), MigrationJobStatus.CREATED,
            Boolean.TRUE.equals(req.dryRun()), def.mappingRevision(),
            def.sourceProfileId(), def.targetProfileId(),
            def.sourceSnapshotId(), def.targetSnapshotId(),
            req.totalRecords(), 0L, 0L, 0L, 0L,
            null, null, null, now, null, null, null, null, null);
        repository.insertJob(job, owner);
        repository.appendEvent(job.id(), owner, "JOB_CREATED", null,
            MigrationJobStatus.CREATED.name(), null, "Migration job created", now);
        return job;
    }

    public List<JobResponse> listJobs(Principal principal) {
        return repository.listJobs(requireOwner(principal));
    }

    public JobResponse getJob(Principal principal, UUID jobId) {
        return findOwnedJob(requireOwner(principal), jobId);
    }

    public List<EventResponse> listEvents(Principal principal, UUID jobId) {
        String owner = requireOwner(principal);
        findOwnedJob(owner, jobId);
        return repository.listEvents(owner, jobId);
    }

    public TimingResponse getTiming(Principal principal, UUID jobId, Long recentRate) {
        JobResponse job = findOwnedJob(requireOwner(principal), jobId);
        TimingSnapshot snap = MigrationEtaEstimator.estimate(
            job.status(), job.startedAt(), job.completedAt(), Instant.now(),
            job.totalRecords(), job.processedRecords(), recentRate);
        return new TimingResponse(
            job.id(), job.status(), snap.elapsedMillis(), snap.recordsPerSecond(),
            snap.etaAvailable(), snap.estimatedRemainingMillis(), snap.confidence(),
            snap.unavailableReason());
    }

    @Transactional
    public JobResponse transition(
        Principal principal,
        UUID jobId,
        MigrationJobStatus target,
        String errorCode,
        String message
    ) {
        String owner = requireOwner(principal);
        JobResponse current = findOwnedJob(owner, jobId);
        if (current.status() == target && target.isTerminal()) {
            return current; // idempotent finalization
        }
        try {
            current.status().assertCanTransitionTo(target);
        } catch (IllegalStateException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, error.getMessage());
        }
        Instant now = nowUtcMicros();
        Instant queuedAt = target == MigrationJobStatus.QUEUED ? now : current.queuedAt();
        Instant startedAt = target == MigrationJobStatus.RUNNING ? now : current.startedAt();
        Instant validationAt = target == MigrationJobStatus.VALIDATING ? now : current.validationStartedAt();
        Instant completedAt = target.isTerminal() ? now : current.completedAt();
        Long durationMillis = (completedAt != null && startedAt != null)
            ? Long.valueOf(Math.max(0L, Duration.between(startedAt, completedAt).toMillis()))
            : current.durationMillis();
        String safeMessage = redact(message);
        String validationStatus = switch (target) {
            case VALIDATING -> "IN_PROGRESS";
            case COMPLETED -> "PASSED";
            case COMPLETED_WITH_WARNINGS -> "PASSED_WITH_WARNINGS";
            default -> current.validationStatus();
        };
        JobResponse updated = new JobResponse(
            current.id(), current.definitionId(), target, current.dryRun(),
            current.mappingRevision(), current.sourceProfileId(), current.targetProfileId(),
            current.sourceSnapshotId(), current.targetSnapshotId(),
            current.totalRecords(), current.processedRecords(), current.succeededRecords(),
            current.skippedRecords(), current.failedRecords(), validationStatus,
            errorCode, safeMessage, current.createdAt(), queuedAt, startedAt,
            validationAt, completedAt, durationMillis);
        repository.updateJobState(updated, owner);
        repository.appendEvent(
            jobId, owner, "STATUS_CHANGED", current.status().name(), target.name(),
            errorCode, safeMessage, now);
        return updated;
    }

    @Transactional
    public JobResponse recordProgress(Principal principal, UUID jobId, ProgressUpdateRequest req) {
        if (req == null) {
            throw badRequest("Progress payload is required");
        }
        if ((req.totalRecords() != null && req.totalRecords() < 0)
            || req.processedRecords() < 0
            || req.succeededRecords() < 0
            || req.skippedRecords() < 0
            || req.failedRecords() < 0) {
            throw badRequest("Progress counts cannot be negative");
        }
        String owner = requireOwner(principal);
        JobResponse current = findOwnedJob(owner, jobId);
        if (current.status().isTerminal()) {
            return current;
        }
        if (req.processedRecords() < current.processedRecords()) {
            throw badRequest("processedRecords cannot decrease");
        }
        Long total = req.totalRecords() != null ? req.totalRecords() : current.totalRecords();
        Instant now = nowUtcMicros();
        JobResponse updated = new JobResponse(
            current.id(), current.definitionId(), current.status(), current.dryRun(),
            current.mappingRevision(), current.sourceProfileId(), current.targetProfileId(),
            current.sourceSnapshotId(), current.targetSnapshotId(),
            total, req.processedRecords(), req.succeededRecords(),
            req.skippedRecords(), req.failedRecords(), current.validationStatus(),
            current.errorCode(), current.errorMessage(), current.createdAt(),
            current.queuedAt(), current.startedAt(), current.validationStartedAt(),
            current.completedAt(), current.durationMillis());
        repository.updateJobState(updated, owner);
        repository.appendEvent(jobId, owner, "PROGRESS_UPDATED", current.status().name(),
            current.status().name(), null, "Processed " + req.processedRecords() + " records", now);
        return updated;
    }

    @Transactional
    public boolean deleteJob(Principal principal, UUID jobId) {
        return repository.deleteJob(requireOwner(principal), jobId) > 0;
    }

    private JobResponse findOwnedJob(String owner, UUID jobId) {
        return repository.findJob(owner, jobId)
            .orElseThrow(() -> notFound("Migration job not found"));
    }

    static String redact(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String sanitized = SECRET_PATTERN.matcher(value).replaceAll("[REDACTED]");
        return sanitized.length() > 1000 ? sanitized.substring(0, 1000) : sanitized;
    }

    private static String requireOwner(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return principal.getName();
    }

    private static ResponseStatusException badRequest(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }

    private static Instant nowUtcMicros() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private static ResponseStatusException notFound(String msg) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, msg);
    }
}
