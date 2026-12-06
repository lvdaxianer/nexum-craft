ALTER TABLE projects ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE workspaces ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_projects_platform_archived
    ON projects (platform_id, archived, id);

CREATE INDEX idx_workspaces_platform_project_archived
    ON workspaces (platform_id, project_id, archived, id);
