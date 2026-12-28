CREATE TABLE article_shares (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    scope_type VARCHAR(32) NOT NULL,
    scope_id UUID NOT NULL,
    workspace_id UUID NOT NULL,
    source_path VARCHAR(512) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content_snapshot TEXT NOT NULL,
    content_hash VARCHAR(128) NOT NULL,
    token_digest VARCHAR(128) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    actor_id UUID NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    status VARCHAR(16) NOT NULL,
    revoked_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_article_shares_platform_token UNIQUE (platform_id, token_digest),
    CONSTRAINT uk_article_shares_idempotency
        UNIQUE (platform_id, scope_type, scope_id, source_path, content_hash, idempotency_key)
);

CREATE INDEX idx_article_shares_scope
    ON article_shares (platform_id, scope_type, scope_id, created_at DESC);

CREATE INDEX idx_article_shares_expiry
    ON article_shares (platform_id, status, expires_at);
