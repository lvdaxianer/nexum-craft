ALTER TABLE project_repositories ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'PENDING';
ALTER TABLE project_repositories ADD COLUMN error_code VARCHAR(64);
ALTER TABLE project_repositories ADD COLUMN error_message VARCHAR(500);
ALTER TABLE project_repositories ADD COLUMN retryable BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE project_repositories ADD CONSTRAINT ck_project_repositories_status
    CHECK (status IN ('PENDING', 'PROCESSING', 'READY', 'FAILED'));
