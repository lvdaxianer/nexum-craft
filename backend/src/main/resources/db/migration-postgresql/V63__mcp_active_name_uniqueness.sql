ALTER TABLE mcp_resources
    DROP CONSTRAINT uk_mcp_resources_platform_name;

CREATE UNIQUE INDEX uk_mcp_resources_platform_name
    ON mcp_resources (platform_id, normalized_name)
    WHERE deleted = FALSE;
