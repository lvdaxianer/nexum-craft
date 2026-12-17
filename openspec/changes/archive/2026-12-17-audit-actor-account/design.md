# Design

## Context

审计记录同时保存 actor_user_id 和 actor_account，但旧的领域审计服务只调用简化构造方法，导致 actor_account 为空。查询服务已经按当前 platform_id 批量加载用户显示名，但没有把同一批用户的 username 作为账号回退。详见 proposal.md 和审计分类、查询规格。

## Goals / Non-Goals

**Goals:**

- 所有带认证主体的业务审计写入都保存 username 快照。
- 查询时对空账号进行同平台用户回退，避免部署迁移前页面继续显示未知账号。
- 用一次性迁移回填已有可关联记录，并确保平台边界。
- 保留匿名登录失败、系统任务和已删除用户的未知账号语义。

**Non-Goals:**

- 不改变审计接口路径、分页参数、响应字段或前端展示协议。
- 不通过显示名反推账号。
- 不回填无法由 actor_user_id 可靠关联的历史记录。

## Decisions

### 1. 在现有审计构造路径中显式传递账号

为 AuditLog 增加包含 actorAccount 的完整构造路径，保留旧构造方法以兼容测试和历史调用；所有接受 AuthenticatedUser 的直接审计服务改为传入 actor.username()。

备选方案是把所有服务迁移到 AuditLogWriter。该方案会同时改变事务传播和审计标签归一化行为，影响范围较大，因此本次选择显式补齐字段，降低回归风险。

### 2. 查询层提供同平台账号回退

AuditLogQueryService 继续通过 findByPlatformIdAndIdIn 批量读取用户，并把 displayName 与 username 组成同一份 actor 元数据。记录已有非空 actorAccount 时保留快照；只有快照为空时才使用当前用户 username。

这样既能兼容新记录，也能在迁移尚未执行或旧数据仍为空时即时恢复可读账号，同时不会因用户删除而误显示其他平台同 ID 用户。

### 3. 使用幂等、同平台条件回填历史数据

新增 Flyway 迁移，仅更新 actor_account 为空的记录，并通过 audit_logs.platform_id = platform_users.platform_id 和 actor_user_id = id 关联。迁移可重复执行，不覆盖已有账号快照，也不触碰匿名事件。

### 4. 不暴露敏感认证信息

只保存已有 AuthenticatedUser.username 账号快照，不保存密码、令牌、Cookie 或原始登录请求体；登录失败仍由注解表达式保存用户提交的账号作为安全审计字段。

## Risks / Trade-offs

- [历史用户已删除] 无法恢复原始账号 → 保留未知账号，并依靠 actor_user_id 与时间信息追踪。
- [用户改名] 新查询回退可能显示当前 username，而历史快照优先保持原值 → 迁移只补空值，不覆盖既有快照。
- [多服务遗漏调用点] 某个旧服务仍可能写入空账号 → 通过全仓库搜索、代表性服务测试和后端测试套件验证。
- [大表回填耗时] UPDATE 可能占用数据库资源 → 只更新空值并使用现有 actor_user_id/平台索引；上线前在目标数据量上评估执行窗口。

## Migration Plan

1. 先部署兼容代码：新增字段写入和查询回退逻辑。
2. 执行 Flyway 回填迁移，补齐同平台可关联的历史记录。
3. 验证审计列表中的新旧记录账号展示，并检查匿名登录失败仍为未知账号。
4. 若迁移需要回滚，停止回填即可；代码保留空值回退和未知账号语义，不依赖回填结果才能运行。
