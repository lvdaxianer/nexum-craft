CREATE TABLE mcp_resources (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    name VARCHAR(128) NOT NULL,
    normalized_name VARCHAR(128) NOT NULL,
    description VARCHAR(500) NOT NULL,
    transport VARCHAR(16) NOT NULL,
    current_version BIGINT NOT NULL,
    resource_lock_version BIGINT NOT NULL DEFAULT 0,
    review_status VARCHAR(16) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    review_comment VARCHAR(500),
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_mcp_resources_platform_name UNIQUE (platform_id, normalized_name),
    CONSTRAINT ck_mcp_resources_transport CHECK (transport IN ('HTTP', 'STDIO')),
    CONSTRAINT ck_mcp_resources_status CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED', 'DISABLED')),
    CONSTRAINT ck_mcp_resources_version CHECK (current_version > 0 AND resource_lock_version >= 0)
);

CREATE INDEX idx_mcp_resources_platform_status
    ON mcp_resources (platform_id, review_status, enabled, deleted, id);

CREATE TABLE mcp_resource_versions (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    mcp_resource_id UUID NOT NULL,
    version BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(128) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256 VARCHAR(128) NOT NULL,
    config_json TEXT NOT NULL,
    current BOOLEAN NOT NULL DEFAULT TRUE,
    review_status VARCHAR(16) NOT NULL,
    review_comment VARCHAR(500),
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_mcp_resource_versions_resource
        FOREIGN KEY (mcp_resource_id) REFERENCES mcp_resources (id),
    CONSTRAINT uk_mcp_resource_versions_resource_version
        UNIQUE (mcp_resource_id, version),
    CONSTRAINT ck_mcp_resource_versions_status
        CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED', 'DISABLED')),
    CONSTRAINT ck_mcp_resource_versions_file_size CHECK (file_size >= 0),
    CONSTRAINT ck_mcp_resource_versions_version CHECK (version > 0 AND lock_version >= 0)
);

CREATE INDEX idx_mcp_resource_versions_platform_resource
    ON mcp_resource_versions (platform_id, mcp_resource_id, version);

CREATE TABLE mcp_platform_revisions (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    revision BIGINT NOT NULL DEFAULT 0,
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_mcp_platform_revisions_platform UNIQUE (platform_id),
    CONSTRAINT ck_mcp_platform_revisions_revision CHECK (revision >= 0 AND lock_version >= 0)
);
