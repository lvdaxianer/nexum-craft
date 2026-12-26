ALTER TABLE platform_users
    ADD COLUMN personal_skill_version BIGINT NOT NULL DEFAULT 1;

ALTER TABLE conversation_sessions
    ADD COLUMN personal_skill_version BIGINT;

ALTER TABLE nexum_session_bindings
    ADD COLUMN personal_skill_version BIGINT;
