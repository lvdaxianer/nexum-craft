ALTER TABLE conversation_sessions
    ADD COLUMN last_event_sequence BIGINT NOT NULL DEFAULT 0;

CREATE INDEX idx_conversation_sessions_event_checkpoint
    ON conversation_sessions (id, last_event_sequence);
