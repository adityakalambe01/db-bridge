CREATE TABLE migration_definitions (
    id UUID PRIMARY KEY,
    owner_name VARCHAR(255) NOT NULL,
    display_name VARCHAR(255) NOT NULL,
    source_profile_id UUID NOT NULL,
    target_profile_id UUID NOT NULL,
    source_snapshot_id UUID,
    target_snapshot_id UUID,
    mapping_revision INTEGER NOT NULL CHECK (mapping_revision >= 1),
    config_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT mig_def_source_fk
        FOREIGN KEY (source_profile_id) REFERENCES connection_profiles(id),
    CONSTRAINT mig_def_target_fk
        FOREIGN KEY (target_profile_id) REFERENCES connection_profiles(id)
);

CREATE INDEX migration_definitions_owner_idx ON migration_definitions(owner_name);

CREATE TABLE migration_jobs (
    id UUID PRIMARY KEY,
    definition_id UUID NOT NULL,
    owner_name VARCHAR(255) NOT NULL,
    status VARCHAR(40) NOT NULL,
    dry_run BOOLEAN NOT NULL DEFAULT FALSE,
    mapping_revision INTEGER NOT NULL,
    source_profile_id UUID NOT NULL,
    target_profile_id UUID NOT NULL,
    source_snapshot_id UUID,
    target_snapshot_id UUID,
    total_records BIGINT,
    processed_records BIGINT NOT NULL DEFAULT 0,
    succeeded_records BIGINT NOT NULL DEFAULT 0,
    skipped_records BIGINT NOT NULL DEFAULT 0,
    failed_records BIGINT NOT NULL DEFAULT 0,
    validation_status VARCHAR(40),
    error_code VARCHAR(100),
    error_message VARCHAR(1000),
    created_at TIMESTAMP NOT NULL,
    queued_at TIMESTAMP,
    started_at TIMESTAMP,
    validation_started_at TIMESTAMP,
    completed_at TIMESTAMP,
    duration_millis BIGINT,
    CONSTRAINT mig_job_def_fk
        FOREIGN KEY (definition_id) REFERENCES migration_definitions(id) ON DELETE CASCADE
);

CREATE INDEX migration_jobs_owner_created_idx ON migration_jobs(owner_name, created_at DESC);
CREATE INDEX migration_jobs_status_idx ON migration_jobs(status);

CREATE TABLE migration_entity_progress (
    id UUID PRIMARY KEY,
    job_id UUID NOT NULL,
    entity_key VARCHAR(255) NOT NULL,
    status VARCHAR(40) NOT NULL,
    total_records BIGINT,
    processed_records BIGINT NOT NULL DEFAULT 0,
    succeeded_records BIGINT NOT NULL DEFAULT 0,
    skipped_records BIGINT NOT NULL DEFAULT 0,
    failed_records BIGINT NOT NULL DEFAULT 0,
    committed_batches BIGINT NOT NULL DEFAULT 0,
    last_key_value VARCHAR(500),
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT mig_entity_job_fk
        FOREIGN KEY (job_id) REFERENCES migration_jobs(id) ON DELETE CASCADE,
    CONSTRAINT mig_entity_unique UNIQUE (job_id, entity_key)
);

CREATE INDEX migration_entity_job_idx ON migration_entity_progress(job_id);

CREATE TABLE migration_events (
    id UUID PRIMARY KEY,
    job_id UUID NOT NULL,
    owner_name VARCHAR(255) NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    from_status VARCHAR(40),
    to_status VARCHAR(40),
    error_code VARCHAR(100),
    message VARCHAR(1000),
    occurred_at TIMESTAMP NOT NULL,
    CONSTRAINT mig_event_job_fk
        FOREIGN KEY (job_id) REFERENCES migration_jobs(id) ON DELETE CASCADE
);

CREATE INDEX migration_events_job_time_idx ON migration_events(job_id, occurred_at ASC);

CREATE TABLE migration_reports (
    id UUID PRIMARY KEY,
    job_id UUID NOT NULL,
    owner_name VARCHAR(255) NOT NULL,
    format VARCHAR(20) NOT NULL,
    summary_json TEXT NOT NULL,
    warnings_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT mig_report_job_fk
        FOREIGN KEY (job_id) REFERENCES migration_jobs(id) ON DELETE CASCADE
);

CREATE INDEX migration_reports_job_idx ON migration_reports(job_id);
