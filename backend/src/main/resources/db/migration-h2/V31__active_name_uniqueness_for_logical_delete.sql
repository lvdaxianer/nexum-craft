ALTER TABLE prompt_resources
    DROP CONSTRAINT uk_prompt_resources_platform_name;

ALTER TABLE prompt_resources
    ADD COLUMN active_normalized_name VARCHAR(128)
        AS (CASE WHEN deleted = FALSE THEN normalized_name ELSE NULL END);

CREATE UNIQUE INDEX uk_prompt_resources_platform_name
    ON prompt_resources (platform_id, active_normalized_name);

ALTER TABLE scenario_templates
    DROP CONSTRAINT uk_scenario_templates_platform_name;

ALTER TABLE scenario_templates
    ADD COLUMN active_normalized_name VARCHAR(128)
        AS (CASE WHEN deleted = FALSE THEN normalized_name ELSE NULL END);

CREATE UNIQUE INDEX uk_scenario_templates_platform_name
    ON scenario_templates (platform_id, active_normalized_name);

ALTER TABLE projects
    ADD COLUMN active_normalized_name VARCHAR(128)
        AS (CASE WHEN deleted = FALSE THEN LOWER(name) ELSE NULL END);

CREATE UNIQUE INDEX uk_projects_platform_name
    ON projects (platform_id, active_normalized_name);
