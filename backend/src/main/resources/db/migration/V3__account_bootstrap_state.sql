CREATE TABLE account_bootstrap_state (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    completed_at TIMESTAMP NOT NULL
);
