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
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {"dbbridge.bootstrap.mode=local", "dbbridge.require-https=false"}
)
@EnabledIfEnvironmentVariable(
    named = "DBBRIDGE_TEST_POSTGRES_URL",
    matches = "jdbc:postgresql://.+"
)
class PostgresMigrationHistoryIntegrationTest {
    @Autowired
    private MigrationLifecycleService service;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.driver-class-name",
            () -> "org.postgresql.Driver");
        registry.add("spring.datasource.url",
            () -> System.getenv("DBBRIDGE_TEST_POSTGRES_URL"));
        registry.add("spring.datasource.username",
            () -> System.getenv("DBBRIDGE_TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password",
            () -> System.getenv("DBBRIDGE_TEST_POSTGRES_PASSWORD"));
    }

    @Test
    void flywayV5AndMetadataLifecycleWorkOnPostgres() {
        Integer v5Count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '5' AND success = TRUE",
            Integer.class);
        assertEquals(1, v5Count);

        String aliceName = "pg-alice-" + UUID.randomUUID();
        String bobName = "pg-bob-" + UUID.randomUUID();
        Principal alice = () -> aliceName;
        Principal bob = () -> bobName;
        UUID srcProfile = insertProfile(alice.getName(), "pg-src");
        UUID tgtProfile = insertProfile(alice.getName(), "pg-tgt");
        UUID defId = null;

        try {
            assertThrows(ResponseStatusException.class, () -> service.createDefinition(
                alice, new CreateDefinitionRequest("bad", srcProfile, tgtProfile, null, null, 1,
                    "{\"password\":\"topsecret\"}")));

            DefinitionResponse def = service.createDefinition(
                alice, new CreateDefinitionRequest("pg-orders-sync", srcProfile, tgtProfile,
                    null, null, 2, "{\"batchSize\":500}"));
            defId = def.id();
            assertEquals(2, def.mappingRevision());

            JobResponse created = service.createJob(
                alice, new CreateJobRequest(def.id(), false, null));
            assertNull(created.totalRecords());
            assertEquals(MigrationJobStatus.CREATED, created.status());
            assertThrows(ResponseStatusException.class, () -> service.getJob(bob, created.id()));
            assertFalse(service.deleteJob(bob, created.id()));

            service.transition(alice, created.id(), MigrationJobStatus.QUEUED, null, "Queued");
            service.transition(alice, created.id(), MigrationJobStatus.RUNNING, null,
                "Started with token=topsecret");
            service.recordProgress(alice, created.id(),
                new ProgressUpdateRequest(1000L, 250L, 250L, 0L, 0L, 50L));
            jdbc.update("UPDATE migration_jobs SET started_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(5)), created.id());

            TimingResponse timing = service.getTiming(alice, created.id(), 50L);
            assertTrue(timing.etaAvailable());
            assertNotNull(timing.estimatedRemainingMillis());

            service.transition(alice, created.id(), MigrationJobStatus.VALIDATING, null,
                "Validating target");
            JobResponse done = service.transition(alice, created.id(),
                MigrationJobStatus.COMPLETED_WITH_WARNINGS, null, "Done with warnings");
            assertNotNull(done.completedAt());
            assertNotNull(done.durationMillis());
            assertEquals("PASSED_WITH_WARNINGS", done.validationStatus());

            // Idempotent finalization keeps original terminal timestamp
            JobResponse retry = service.transition(alice, created.id(),
                MigrationJobStatus.COMPLETED_WITH_WARNINGS, null, "Retry finalize");
            assertEquals(done.completedAt(), retry.completedAt());

            List<EventResponse> events = service.listEvents(alice, created.id());
            assertEquals(6, events.size());
            assertTrue(events.stream().noneMatch(e ->
                e.message() != null && e.message().contains("topsecret")));

            // Explicit delete cascades events and reports
            assertTrue(service.deleteJob(alice, created.id()));
            Integer remainingEvents = jdbc.queryForObject(
                "SELECT COUNT(*) FROM migration_events WHERE job_id = ?",
                Integer.class, created.id());
            assertEquals(0, remainingEvents);
        } finally {
            if (defId != null) {
                jdbc.update("DELETE FROM migration_definitions WHERE id = ?", defId);
            }
            jdbc.update("DELETE FROM connection_profiles WHERE id IN (?, ?)", srcProfile, tgtProfile);
        }
    }

    private UUID insertProfile(String owner, String name) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbc.update(
            """
            INSERT INTO connection_profiles (
                id, owner_name, display_name, connector_id, options_json,
                secret_reference, timeout_seconds, created_at, updated_at
            ) VALUES (?, ?, ?, 'postgresql', '{}', 'ref-pg-1', 10, ?, ?)
            """,
            id, owner, name, Timestamp.from(now), Timestamp.from(now));
        return id;
    }
}
