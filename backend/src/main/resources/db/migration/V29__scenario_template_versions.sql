ALTER TABLE scenario_templates ADD COLUMN published_version INTEGER NOT NULL DEFAULT 0;

ALTER TABLE project_template_snapshots ADD COLUMN source_template_version INTEGER;

CREATE TABLE scenario_template_versions (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    template_id UUID NOT NULL REFERENCES scenario_templates (id),
    version INTEGER NOT NULL,
    name VARCHAR(128) NOT NULL,
    icon VARCHAR(32) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    prompt_id UUID NOT NULL,
    prompt_version_id UUID NOT NULL,
    prompt_content TEXT NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    published_by VARCHAR(128),
    published_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_scenario_template_versions_template_version UNIQUE (template_id, version),
    CONSTRAINT ck_scenario_template_versions_number CHECK (version > 0),
    CONSTRAINT ck_scenario_template_versions_publication CHECK (
        (published = FALSE AND published_at IS NULL)
        OR (published = TRUE AND published_at IS NOT NULL)
    )
);

CREATE TABLE scenario_template_version_skills (
    id UUID PRIMARY KEY,
    version_id UUID NOT NULL REFERENCES scenario_template_versions (id),
    skill_id UUID NOT NULL,
    skill_version BIGINT NOT NULL,
    skill_name VARCHAR(128) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    sort_order INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_scenario_template_version_skills_version CHECK (skill_version > 0),
    CONSTRAINT ck_scenario_template_version_skills_sort_order CHECK (sort_order >= 0)
);

INSERT INTO scenario_template_versions (
    id, platform_id, template_id, version, name, icon, description,
    prompt_id, prompt_version_id, prompt_content, content_hash,
    published, published_by, published_at, created_at, updated_at
)
SELECT
    id, platform_id, id, 1, name, icon, description,
    prompt_id, prompt_version_id, prompt_snapshot,
    CONCAT('legacy-', CAST(id AS VARCHAR)),
    CASE WHEN publication_status = 'PUBLIC' THEN TRUE ELSE FALSE END,
    CASE WHEN publication_status = 'PUBLIC' THEN reviewed_by ELSE NULL END,
    CASE WHEN publication_status = 'PUBLIC' THEN updated_at ELSE NULL END,
    created_at, updated_at
FROM scenario_templates;

INSERT INTO scenario_template_version_skills (
    id, version_id, skill_id, skill_version, skill_name, object_key,
    sort_order, created_at, updated_at
)
SELECT
    id, template_id, skill_id, skill_version, skill_name, object_key,
    sort_order, created_at, updated_at
FROM scenario_template_skills;

UPDATE scenario_templates
SET published_version = CASE
    WHEN publication_status = 'PUBLIC' THEN 1
    ELSE 0
END;

UPDATE project_template_snapshots
SET source_template_version = 1
WHERE source_template_id IS NOT NULL;

CREATE INDEX idx_scenario_template_versions_template
    ON scenario_template_versions (template_id, version DESC);
CREATE INDEX idx_scenario_template_versions_platform_published
    ON scenario_template_versions (platform_id, published, template_id, version DESC);
CREATE INDEX idx_scenario_template_version_skills_version
    ON scenario_template_version_skills (version_id, sort_order, id);
