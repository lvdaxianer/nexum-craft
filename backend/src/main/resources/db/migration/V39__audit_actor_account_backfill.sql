-- 回填可关联的审计操作者账号，不覆盖已有账号快照。
UPDATE audit_logs
SET actor_account = (
    SELECT platform_users.username
    FROM platform_users
    WHERE platform_users.platform_id = audit_logs.platform_id
      AND platform_users.id = audit_logs.actor_user_id
)
WHERE EXISTS (
    SELECT 1
    FROM platform_users
    WHERE platform_users.platform_id = audit_logs.platform_id
      AND platform_users.id = audit_logs.actor_user_id
)
  AND (audit_logs.actor_account IS NULL OR btrim(audit_logs.actor_account) = '');
