ALTER TABLE conversation_sessions
    ADD COLUMN idempotency_scope VARCHAR(32) NOT NULL DEFAULT 'CREATE';

ALTER TABLE conversation_sessions
    DROP CONSTRAINT uk_conversation_sessions_create_request;

ALTER TABLE conversation_sessions
    ADD CONSTRAINT uk_conversation_sessions_request
        UNIQUE (platform_id, owner_id, idempotency_scope, idempotency_key);

DROP INDEX idx_conversation_sessions_idempotency;

CREATE INDEX idx_conversation_sessions_idempotency
    ON conversation_sessions (platform_id, owner_id, idempotency_scope, idempotency_key);
