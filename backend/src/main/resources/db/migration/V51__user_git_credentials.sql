CREATE TABLE git_credentials (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    user_id UUID NOT NULL REFERENCES platform_users (id),
    match_prefix VARCHAR(512) NOT NULL,
    credential_type VARCHAR(16) NOT NULL,
    username VARCHAR(128) NOT NULL,
    secret_ciphertext TEXT NOT NULL,
    passphrase_ciphertext TEXT,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_git_credentials_type CHECK (credential_type IN ('SSH', 'HTTPS'))
);

CREATE INDEX idx_git_credentials_user_enabled
    ON git_credentials (platform_id, user_id, enabled, updated_at, id);

CREATE INDEX idx_git_credentials_prefix
    ON git_credentials (platform_id, user_id, match_prefix);
