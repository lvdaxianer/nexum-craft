CREATE TABLE conversation_session_workspaces (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    owner_id UUID NOT NULL,
    name VARCHAR(128) NOT NULL,
    workspace_type VARCHAR(32) NOT NULL,
    branch VARCHAR(128) NOT NULL,
    root_path VARCHAR(1024) NOT NULL,
    tags VARCHAR(2000) NOT NULL DEFAULT '[]',
    status VARCHAR(32) NOT NULL,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_conversation_session_workspaces_type
        CHECK (workspace_type IN ('GIT', 'FOLDER', 'BLANK')),
    CONSTRAINT ck_conversation_session_workspaces_status
        CHECK (status IN ('READY', 'RUNNING', 'PAUSED'))
);

CREATE INDEX idx_conversation_session_workspaces_owner
    ON conversation_session_workspaces (platform_id, owner_id, id);

CREATE TABLE conversation_sessions (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    owner_id UUID NOT NULL,
    workspace_id UUID NOT NULL,
    runtime_session_id VARCHAR(128) NOT NULL,
    title VARCHAR(255) NOT NULL,
    title_source VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    forked_from_id UUID,
    last_message_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_conversation_sessions_workspace
        FOREIGN KEY (workspace_id) REFERENCES conversation_session_workspaces (id),
    CONSTRAINT fk_conversation_sessions_forked_from
        FOREIGN KEY (forked_from_id) REFERENCES conversation_sessions (id),
    CONSTRAINT uk_conversation_sessions_workspace UNIQUE (platform_id, workspace_id),
    CONSTRAINT uk_conversation_sessions_runtime UNIQUE (platform_id, runtime_session_id),
    CONSTRAINT ck_conversation_sessions_title_source
        CHECK (title_source IN ('DEFAULT', 'GENERATED', 'MANUAL')),
    CONSTRAINT ck_conversation_sessions_status
        CHECK (status IN ('ACTIVE', 'ARCHIVED'))
);

CREATE INDEX idx_conversation_sessions_owner_status
    ON conversation_sessions (platform_id, owner_id, status, updated_at, id);

CREATE TABLE conversation_tags (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    owner_id UUID NOT NULL,
    name VARCHAR(64) NOT NULL,
    normalized_name VARCHAR(64) NOT NULL,
    color VARCHAR(32) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_conversation_tags_owner_name
        UNIQUE (platform_id, owner_id, normalized_name)
);

CREATE TABLE conversation_session_tags (
    session_id UUID NOT NULL,
    tag_id UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (session_id, tag_id),
    CONSTRAINT fk_conversation_session_tags_session
        FOREIGN KEY (session_id) REFERENCES conversation_sessions (id),
    CONSTRAINT fk_conversation_session_tags_tag
        FOREIGN KEY (tag_id) REFERENCES conversation_tags (id)
);

CREATE INDEX idx_conversation_session_tags_tag
    ON conversation_session_tags (tag_id, session_id);
