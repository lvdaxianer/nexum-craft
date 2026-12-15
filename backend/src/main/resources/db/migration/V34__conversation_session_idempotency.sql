ALTER TABLE conversation_sessions
    ADD COLUMN idempotency_key VARCHAR(128);

ALTER TABLE conversation_sessions
    ADD COLUMN request_fingerprint VARCHAR(128);

ALTER TABLE conversation_sessions
    ADD CONSTRAINT uk_conversation_sessions_create_request
        UNIQUE (platform_id, owner_id, idempotency_key);

CREATE INDEX idx_conversation_sessions_idempotency
    ON conversation_sessions (platform_id, owner_id, idempotency_key);
