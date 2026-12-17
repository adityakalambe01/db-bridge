CREATE TABLE connection_profiles (
    id UUID PRIMARY KEY,
    owner_name VARCHAR(255) NOT NULL,
    display_name VARCHAR(255) NOT NULL,
    connector_id VARCHAR(100) NOT NULL,
    options_json TEXT NOT NULL,
    secret_reference VARCHAR(255),
    timeout_seconds INTEGER NOT NULL CHECK (timeout_seconds > 0),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX connection_profiles_owner_idx ON connection_profiles(owner_name);

CREATE TABLE schema_snapshots (
    id UUID PRIMARY KEY,
    profile_id UUID NOT NULL,
    owner_name VARCHAR(255) NOT NULL,
    discovery_json TEXT NOT NULL,
    discovered_at TIMESTAMP NOT NULL,
    CONSTRAINT schema_snapshot_profile_fk
        FOREIGN KEY (profile_id) REFERENCES connection_profiles(id) ON DELETE CASCADE
);

CREATE INDEX schema_snapshots_profile_idx ON schema_snapshots(profile_id);
