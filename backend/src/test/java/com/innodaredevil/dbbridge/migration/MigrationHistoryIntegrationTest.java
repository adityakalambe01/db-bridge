package com.innodaredevil.dbbridge.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateDefinitionRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.CreateJobRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.DefinitionResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.EventResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.ProgressUpdateRequest;
import com.innodaredevil.dbbridge.migration.MigrationDtos.TimingResponse;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class MigrationHistoryIntegrationTest {
    @Autowired
    private MigrationLifecycleService service;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void persistsLifecycleEventsTimingAndOwnerIsolation() {
        Principal alice = () -> "alice";
        Principal bob = () -> "bob";
        UUID srcProfile = insertProfile("alice", "src");
        UUID tgtProfile = insertProfile("alice", "tgt");

        assertThrows(ResponseStatusException.class, () -> service.createDefinition(
            alice, new CreateDefinitionRequest("bad", srcProfile, tgtProfile, null, null, 1,
                "{\"url\":\"postgres://user:secret@host/db\"}")));
        assertThrows(ResponseStatusException.class, () -> service.createDefinition(
            alice, new CreateDefinitionRequest("bad-json", srcProfile, tgtProfile, null, null, 1,
                "{\"password\":\"supersecret\"}")));

        DefinitionResponse def = service.createDefinition(
            alice, new CreateDefinitionRequest("orders-sync", srcProfile, tgtProfile, null, null, 1,
                "{\"batchSize\":500}"));

        // Unknown total stays null, not zero
        JobResponse created = service.createJob(alice, new CreateJobRequest(def.id(), false, null));
        assertNull(created.totalRecords());
        assertEquals(MigrationJobStatus.CREATED, created.status());

        // Bob cannot read Alice's job
        assertThrows(ResponseStatusException.class, () -> service.getJob(bob, created.id()));

        service.transition(alice, created.id(), MigrationJobStatus.QUEUED, null, "Queued");
        service.transition(alice, created.id(), MigrationJobStatus.RUNNING, null,
            "Started with password=supersecret");
        service.recordProgress(alice, created.id(), new ProgressUpdateRequest(null, 250, 250, 0, 0, 50L));
        assertThrows(ResponseStatusException.class, () -> service.recordProgress(
            alice, created.id(), new ProgressUpdateRequest(null, -1, 0, 0, 0, null)));
        assertThrows(ResponseStatusException.class, () -> service.recordProgress(
            alice, created.id(), new ProgressUpdateRequest(null, 100, 100, 0, 0, null)));

        TimingResponse timing = service.getTiming(alice, created.id(), 50L);
        assertFalse(timing.etaAvailable());
        assertEquals("Total record count is unknown", timing.unavailableReason());

        service.transition(alice, created.id(), MigrationJobStatus.VALIDATING, null, "Validating");
        JobResponse done = service.transition(
            alice, created.id(), MigrationJobStatus.COMPLETED_WITH_WARNINGS, null, "Done with warnings");
        assertNotNull(done.completedAt());
        assertNotNull(done.durationMillis());
        assertEquals("PASSED_WITH_WARNINGS", done.validationStatus());

        // Idempotent terminal transition
        JobResponse doneAgain = service.transition(
            alice, created.id(), MigrationJobStatus.COMPLETED_WITH_WARNINGS, null, "Retry finalize");
        assertEquals(done.completedAt(), doneAgain.completedAt());

        List<EventResponse> events = service.listEvents(alice, created.id());
        assertEquals(6, events.size());
        assertTrue(events.stream().noneMatch(e ->
            e.message() != null && e.message().contains("supersecret")));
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
            id, owner, name, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        return id;
    }
}
