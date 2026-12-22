package com.innodaredevil.dbbridge.migration;

import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateDefinitionRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateJobRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.DefinitionResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.EventResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.ProgressUpdateRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.TimingResponse;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/migrations")
public class MigrationController {
    private final MigrationLifecycleService service;
    private final MongoToPostgresRunner runner;

    public MigrationController(
        MigrationLifecycleService service,
        MongoToPostgresRunner runner
    ) {
        this.service = service;
        this.runner = runner;
    }

    @PostMapping("/definitions")
    @ResponseStatus(HttpStatus.CREATED)
    public DefinitionResponse createDefinition(
        Principal principal,
        @RequestBody CreateDefinitionRequest request
    ) {
        return service.createDefinition(principal, request);
    }

    @GetMapping("/definitions")
    public List<DefinitionResponse> listDefinitions(Principal principal) {
        return service.listDefinitions(principal);
    }

    @PostMapping("/jobs")
    @ResponseStatus(HttpStatus.CREATED)
    public JobResponse createJob(Principal principal, @RequestBody CreateJobRequest request) {
        return service.createJob(principal, request);
    }

    @GetMapping("/jobs")
    public List<JobResponse> listJobs(Principal principal) {
        return service.listJobs(principal);
    }

    @GetMapping("/jobs/{id}")
    public JobResponse getJob(Principal principal, @PathVariable("id") UUID id) {
        return service.getJob(principal, id);
    }

    @GetMapping("/jobs/{id}/events")
    public List<EventResponse> listEvents(Principal principal, @PathVariable("id") UUID id) {
        return service.listEvents(principal, id);
    }

    @GetMapping("/jobs/{id}/timing")
    public TimingResponse getTiming(
        Principal principal,
        @PathVariable("id") UUID id,
        @RequestParam(value = "recentRate", required = false) Long recentRate
    ) {
        return service.getTiming(principal, id, recentRate);
    }

    @PostMapping("/jobs/{id}/progress")
    public JobResponse recordProgress(
        Principal principal,
        @PathVariable("id") UUID id,
        @RequestBody ProgressUpdateRequest request
    ) {
        return service.recordProgress(principal, id, request);
    }

    @PostMapping("/jobs/{id}/start")
    public JobResponse startJob(Principal principal, @PathVariable("id") UUID id) {
        JobResponse current = service.getJob(principal, id);
        if (current.status() == MigrationJobStatus.CREATED) {
            service.transition(principal, id, MigrationJobStatus.QUEUED, null, "Queued for execution");
        }
        JobResponse running = service.transition(
            principal, id, MigrationJobStatus.RUNNING, null, "Execution started");
        runner.launch(principal, id);
        return running;
    }

    @PostMapping("/jobs/{id}/cancel")
    public JobResponse cancelJob(Principal principal, @PathVariable("id") UUID id) {
        return service.transition(
            principal, id, MigrationJobStatus.CANCELLED, null, "Cancelled by user");
    }

    @DeleteMapping("/jobs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteJob(Principal principal, @PathVariable("id") UUID id) {
        if (!service.deleteJob(principal, id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Migration job not found");
        }
    }
}
