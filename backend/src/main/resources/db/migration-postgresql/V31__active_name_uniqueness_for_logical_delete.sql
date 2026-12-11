ALTER TABLE prompt_resources
    DROP CONSTRAINT uk_prompt_resources_platform_name;

CREATE UNIQUE INDEX uk_prompt_resources_platform_name
    ON prompt_resources (platform_id, normalized_name)
    WHERE deleted = FALSE;

ALTER TABLE scenario_templates
    DROP CONSTRAINT uk_scenario_templates_platform_name;

CREATE UNIQUE INDEX uk_scenario_templates_platform_name
    ON scenario_templates (platform_id, normalized_name)
    WHERE deleted = FALSE;

CREATE UNIQUE INDEX uk_projects_platform_name
    ON projects (platform_id, lower(name))
    WHERE deleted = FALSE;
