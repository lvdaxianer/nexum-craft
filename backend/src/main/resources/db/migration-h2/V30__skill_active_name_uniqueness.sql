ALTER TABLE skill_resources
    DROP CONSTRAINT uk_skill_resources_platform_normalized_name;

ALTER TABLE skill_resources
    ADD COLUMN active_normalized_name VARCHAR(128)
        AS (CASE WHEN deleted = FALSE THEN normalized_name ELSE NULL END);

CREATE UNIQUE INDEX uk_skill_resources_platform_normalized_name
    ON skill_resources (platform_id, active_normalized_name);
