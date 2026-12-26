DROP INDEX uk_skill_resources_platform_normalized_name;

ALTER TABLE skill_resources DROP COLUMN active_normalized_name;

ALTER TABLE skill_resources
    ADD COLUMN public_active_normalized_name VARCHAR(128)
        AS (CASE WHEN deleted = FALSE AND owner_id IS NULL THEN normalized_name ELSE NULL END);

ALTER TABLE skill_resources
    ADD COLUMN personal_active_normalized_name VARCHAR(256)
        AS (CASE WHEN deleted = FALSE AND owner_id IS NOT NULL
            THEN CAST(owner_id AS VARCHAR) || '|' || normalized_name ELSE NULL END);

CREATE UNIQUE INDEX uk_skill_resources_platform_public_name
    ON skill_resources (platform_id, public_active_normalized_name);

CREATE UNIQUE INDEX uk_skill_resources_platform_personal_name
    ON skill_resources (platform_id, personal_active_normalized_name);
