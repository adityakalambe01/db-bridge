ALTER TABLE application_accounts ADD COLUMN role VARCHAR(32) NOT NULL DEFAULT 'ADMIN';
CREATE INDEX account_audit_account_idx ON account_audit_events(account_id);
