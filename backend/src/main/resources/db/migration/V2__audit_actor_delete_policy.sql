-- 审计记录独立于操作者生命周期，删除用户时保留记录并清空操作者引用。

ALTER TABLE audit_logs
    DROP CONSTRAINT fk_audit_logs_actor;

ALTER TABLE audit_logs
    ADD CONSTRAINT fk_audit_logs_actor
        FOREIGN KEY (actor_user_id) REFERENCES platform_users (id)
        ON DELETE SET NULL;
