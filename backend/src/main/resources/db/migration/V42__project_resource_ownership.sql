ALTER TABLE projects ADD COLUMN owner_id UUID;

ALTER TABLE projects
    ADD CONSTRAINT fk_projects_owner
    FOREIGN KEY (owner_id) REFERENCES platform_users (id);

CREATE INDEX idx_projects_platform_owner_deleted
    ON projects (platform_id, owner_id, deleted, id);
