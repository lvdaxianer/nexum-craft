ALTER TABLE platform_users ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE platform_users ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE platform_users ADD COLUMN deleted_by UUID;
CREATE INDEX idx_platform_users_platform_deleted
    ON platform_users (platform_id, deleted, id);
