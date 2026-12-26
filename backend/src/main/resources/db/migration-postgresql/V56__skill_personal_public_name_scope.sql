DROP INDEX uk_skill_resources_platform_normalized_name;

CREATE UNIQUE INDEX uk_skill_resources_platform_public_name
    ON skill_resources (platform_id, normalized_name)
    WHERE deleted = FALSE AND owner_id IS NULL;

CREATE UNIQUE INDEX uk_skill_resources_platform_personal_name
    ON skill_resources (platform_id, owner_id, normalized_name)
    WHERE deleted = FALSE AND owner_id IS NOT NULL;
