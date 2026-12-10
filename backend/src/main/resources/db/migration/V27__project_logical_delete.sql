ALTER TABLE projects DROP CONSTRAINT uk_projects_platform_name;

ALTER TABLE projects ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE projects ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE projects ADD COLUMN deleted_by VARCHAR(128);

CREATE INDEX idx_projects_platform_deleted_archived
    ON projects (platform_id, deleted, archived, id);
