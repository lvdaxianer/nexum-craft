-- 审计日志分类、中文语义和受控请求元数据。
-- 先补充可空字段并回填历史记录，再收紧审计类型，兼容滚动发布。

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS audit_type VARCHAR(16);

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS actor_account VARCHAR(128);

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS action_label VARCHAR(128);

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS target_type_label VARCHAR(128);

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS target_name VARCHAR(128);

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS client_ip VARCHAR(64);

ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS user_agent VARCHAR(512);

UPDATE audit_logs
SET audit_type = 'OPERATION'
WHERE audit_type IS NULL;

ALTER TABLE audit_logs
    ALTER COLUMN audit_type SET DEFAULT 'OPERATION';

ALTER TABLE audit_logs
    ALTER COLUMN audit_type SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_audit_logs_platform_type_created
    ON audit_logs (platform_id, audit_type, created_at, id);
