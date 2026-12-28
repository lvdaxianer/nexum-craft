ALTER TABLE conversation_sessions
    ADD COLUMN text_model_id UUID;

ALTER TABLE conversation_sessions
    ADD COLUMN multimodal_model_id UUID;

CREATE INDEX idx_conversation_sessions_model_binding
    ON conversation_sessions (platform_id, text_model_id, multimodal_model_id);
