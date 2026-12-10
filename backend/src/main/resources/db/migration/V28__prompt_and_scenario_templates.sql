CREATE TABLE prompt_resources (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    name VARCHAR(128) NOT NULL,
    normalized_name VARCHAR(128) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    tags_json TEXT NOT NULL DEFAULT '[]',
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    review_comment VARCHAR(500),
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    publication_status VARCHAR(32) NOT NULL DEFAULT 'OFFLINE',
    current_version INTEGER NOT NULL DEFAULT 1,
    lock_version BIGINT NOT NULL DEFAULT 0,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_prompt_resources_platform_name UNIQUE (platform_id, normalized_name),
    CONSTRAINT ck_prompt_resources_review CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_prompt_resources_publication CHECK (publication_status IN ('OFFLINE', 'PUBLIC'))
);

CREATE TABLE prompt_versions (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    prompt_id UUID NOT NULL REFERENCES prompt_resources (id),
    version INTEGER NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_prompt_versions_number UNIQUE (prompt_id, version)
);

CREATE TABLE scenario_templates (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    name VARCHAR(128) NOT NULL,
    normalized_name VARCHAR(128) NOT NULL,
    icon VARCHAR(32) NOT NULL DEFAULT '🧩',
    description VARCHAR(500) NOT NULL DEFAULT '',
    prompt_id UUID NOT NULL REFERENCES prompt_resources (id),
    prompt_version_id UUID NOT NULL REFERENCES prompt_versions (id),
    prompt_snapshot TEXT NOT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    review_comment VARCHAR(500),
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    publication_status VARCHAR(32) NOT NULL DEFAULT 'OFFLINE',
    lock_version BIGINT NOT NULL DEFAULT 0,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_scenario_templates_platform_name UNIQUE (platform_id, normalized_name)
);

CREATE TABLE scenario_template_skills (
    id UUID PRIMARY KEY,
    template_id UUID NOT NULL REFERENCES scenario_templates (id),
    skill_id UUID NOT NULL REFERENCES skill_resources (id),
    skill_version BIGINT NOT NULL,
    skill_name VARCHAR(128) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

ALTER TABLE projects DROP CONSTRAINT ck_projects_scenario;
ALTER TABLE projects ADD CONSTRAINT ck_projects_scenario
    CHECK (scenario_key IN ('QA', 'DELIVERY', 'CUSTOM'));

ALTER TABLE projects ADD COLUMN template_id UUID;
ALTER TABLE projects ADD COLUMN prompt_snapshot TEXT;

CREATE TABLE project_template_snapshots (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL UNIQUE REFERENCES projects (id),
    source_template_id UUID,
    template_name VARCHAR(128) NOT NULL,
    prompt_id UUID NOT NULL,
    prompt_version_id UUID NOT NULL,
    prompt_content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE project_template_snapshot_skills (
    id UUID PRIMARY KEY,
    snapshot_id UUID NOT NULL REFERENCES project_template_snapshots (id),
    skill_id UUID NOT NULL,
    skill_version BIGINT NOT NULL,
    skill_name VARCHAR(128) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    sort_order INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_prompt_resources_platform_publication
    ON prompt_resources (platform_id, enabled, publication_status, id);
CREATE INDEX idx_scenario_templates_platform_publication
    ON scenario_templates (platform_id, enabled, publication_status, id);
