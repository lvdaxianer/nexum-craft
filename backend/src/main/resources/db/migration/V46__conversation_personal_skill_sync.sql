ALTER TABLE conversation_sessions
    ADD COLUMN personal_skill_fingerprint VARCHAR(128);

CREATE INDEX idx_conversation_sessions_personal_skill
    ON conversation_sessions (platform_id, owner_id, personal_skill_fingerprint, id);
