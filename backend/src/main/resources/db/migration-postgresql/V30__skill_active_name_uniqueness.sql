ALTER TABLE skill_resources
    DROP CONSTRAINT uk_skill_resources_platform_normalized_name;

CREATE UNIQUE INDEX uk_skill_resources_platform_normalized_name
    ON skill_resources (platform_id, normalized_name)
    WHERE deleted = FALSE;
