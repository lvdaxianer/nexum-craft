ALTER TABLE mcp_resources
    DROP CONSTRAINT uk_mcp_resources_platform_name;

ALTER TABLE mcp_resources
    ADD COLUMN active_normalized_name VARCHAR(128)
        AS (CASE WHEN deleted = FALSE THEN normalized_name ELSE NULL END);

CREATE UNIQUE INDEX uk_mcp_resources_platform_name
    ON mcp_resources (platform_id, active_normalized_name);
