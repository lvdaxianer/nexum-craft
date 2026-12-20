ALTER TABLE skill_resources ADD COLUMN owner_id UUID;

ALTER TABLE skill_resources
    ADD CONSTRAINT fk_skill_resources_owner
    FOREIGN KEY (owner_id) REFERENCES platform_users (id);

CREATE INDEX idx_skill_resources_platform_owner
    ON skill_resources (platform_id, owner_id, deleted, id);

CREATE TABLE skill_user_library (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    user_id UUID NOT NULL,
    skill_resource_id UUID NOT NULL REFERENCES skill_resources (id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_skill_user_library_user
        FOREIGN KEY (user_id) REFERENCES platform_users (id),
    CONSTRAINT uk_skill_user_library_resource
        UNIQUE (platform_id, user_id, skill_resource_id)
);

CREATE INDEX idx_skill_user_library_platform_user
    ON skill_user_library (platform_id, user_id, created_at, id);
