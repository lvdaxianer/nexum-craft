CREATE TABLE project_materials (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    project_id UUID NOT NULL REFERENCES projects (id),
    title VARCHAR(160) NOT NULL,
    content TEXT NOT NULL,
    group_name VARCHAR(128),
    tags_json TEXT NOT NULL DEFAULT '[]',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    ai_searchable BOOLEAN NOT NULL DEFAULT TRUE,
    current_version INTEGER NOT NULL DEFAULT 1,
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_project_materials_status CHECK (status IN ('ACTIVE', 'DEPRECATED')),
    CONSTRAINT uk_project_materials_project_group_title UNIQUE (project_id, group_name, title)
);

CREATE TABLE project_material_versions (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    material_id UUID NOT NULL REFERENCES project_materials (id),
    version INTEGER NOT NULL,
    title VARCHAR(160) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_project_material_versions_number UNIQUE (material_id, version)
);

CREATE INDEX idx_project_materials_project_status_updated
    ON project_materials (platform_id, project_id, status, updated_at DESC);

CREATE INDEX idx_project_material_versions_material_version
    ON project_material_versions (material_id, version DESC);
