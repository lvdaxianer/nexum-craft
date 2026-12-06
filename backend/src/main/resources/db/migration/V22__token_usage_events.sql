CREATE TABLE token_usage_events (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    event_id VARCHAR(128) NOT NULL,
    run_id VARCHAR(128) NOT NULL,
    session_id VARCHAR(128) NOT NULL,
    user_id UUID NOT NULL,
    project_id UUID NOT NULL,
    workspace_id UUID NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    model_calls INTEGER NOT NULL,
    prompt_tokens BIGINT,
    completion_tokens BIGINT,
    context_tokens BIGINT,
    total_tokens BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_token_usage_event UNIQUE (platform_id, event_id, run_id),
    CONSTRAINT fk_token_usage_user FOREIGN KEY (user_id) REFERENCES platform_users (id),
    CONSTRAINT fk_token_usage_project FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_token_usage_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces (id),
    CONSTRAINT ck_token_usage_model_calls CHECK (model_calls >= 0),
    CONSTRAINT ck_token_usage_prompt_tokens CHECK (prompt_tokens IS NULL OR prompt_tokens >= 0),
    CONSTRAINT ck_token_usage_completion_tokens CHECK (completion_tokens IS NULL OR completion_tokens >= 0),
    CONSTRAINT ck_token_usage_context_tokens CHECK (context_tokens IS NULL OR context_tokens >= 0),
    CONSTRAINT ck_token_usage_total_tokens CHECK (total_tokens IS NULL OR total_tokens >= 0)
);

CREATE INDEX idx_token_usage_platform_time
    ON token_usage_events (platform_id, occurred_at DESC);

CREATE INDEX idx_token_usage_project_time
    ON token_usage_events (platform_id, project_id, occurred_at DESC);

CREATE INDEX idx_token_usage_user_time
    ON token_usage_events (platform_id, user_id, occurred_at DESC);
