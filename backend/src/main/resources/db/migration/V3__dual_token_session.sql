ALTER TABLE user_sessions
    ADD COLUMN refresh_token_hash VARCHAR(128);

ALTER TABLE user_sessions
    ADD COLUMN refresh_expires_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE user_sessions
    ADD COLUMN refresh_token_version BIGINT NOT NULL DEFAULT 1;

ALTER TABLE user_sessions
    ADD COLUMN revoke_reason VARCHAR(128);

ALTER TABLE user_sessions
    ADD CONSTRAINT uk_user_sessions_platform_refresh_token
        UNIQUE (platform_id, refresh_token_hash);

CREATE INDEX idx_user_sessions_platform_refresh
    ON user_sessions (platform_id, user_id, refresh_expires_at);
