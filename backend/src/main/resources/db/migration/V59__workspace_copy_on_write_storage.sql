ALTER TABLE workspaces ADD COLUMN baseline_key VARCHAR(128) NOT NULL DEFAULT '';
ALTER TABLE workspaces ADD COLUMN storage_mode VARCHAR(32) NOT NULL DEFAULT 'DIRECT';

ALTER TABLE workspaces ADD CONSTRAINT ck_workspaces_storage_mode
    CHECK (storage_mode IN ('DIRECT', 'REFLINK', 'COPY_FALLBACK'));
