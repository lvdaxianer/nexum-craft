CREATE TABLE project_repositories (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    project_id UUID NOT NULL REFERENCES projects (id),
    source VARCHAR(512) NOT NULL,
    purpose VARCHAR(128),
    branch VARCHAR(128) NOT NULL,
    directory_name VARCHAR(128) NOT NULL,
    sort_order INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_project_repositories_platform_project_source
        UNIQUE (platform_id, project_id, source),
    CONSTRAINT uk_project_repositories_platform_project_directory
        UNIQUE (platform_id, project_id, directory_name),
    CONSTRAINT ck_project_repositories_sort_order CHECK (sort_order >= 0)
);

CREATE INDEX idx_project_repositories_platform_project_order
    ON project_repositories (platform_id, project_id, sort_order, id);
