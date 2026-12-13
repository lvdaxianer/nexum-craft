# Design

## Context

参见 `proposal.md` 的动机和 `specs/` 中的行为契约。当前 Runtime 边界由 `HttpNexumSkillGateway` 负责，但它仍发送旧版 `address` 字段并把 Runtime 返回的 id 当作后续 Session 绑定标识。`ProjectTemplateSessionProvisioner` 还会先注册所有模板 Skill，再逐个 PUT 到 Session。Skill 包则保存在 Dinghai 文件存储中，Runtime 只能读取服务端共享文件系统路径。

## Goals / Non-Goals

**Goals:**

- 让 Global Skill 与 Session 私有 Skill 使用 nexum-ai 当前 API 语义。
- 在 Skill 广场提供带权限、并发锁和审计的 Global 引用生命周期。
- 保证任何影响当前 Skill 内容或可用性的变更都会先解除 Global 引用。
- 保留平台 ZIP、版本快照和模板项目行为的独立性。
- 通过批量 Session Skill 请求减少远程调用次数，并让重试保持幂等。

**Non-Goals:**

- 不把模板 Skill 自动提升为 Global Skill。
- 不改变 Skill 广场 `PUBLIC` 发布目录的语义。
- 不实现多个平台共享同一个 Runtime 时的 Skill 名称命名空间；当前部署假设一个私有 Runtime 服务一个平台。
- 不删除平台对象存储中的 ZIP，也不让 Runtime 成为平台 Skill 的主数据源。

## Decisions

### 1. 以平台状态作为 Global 引用事实来源

在 `skill_resources` 增加 `global_referenced` 布尔字段，并在 `SkillResponse` 返回 `globalReferenced`。Global 引用服务在持有逻辑 Skill 行锁并校验 `resourceLockVersion` 后执行 Runtime 操作，成功才提交数据库状态。

选择持久化状态而不是每次列表查询 Runtime：

- Skill 广场刷新不依赖 Runtime 列表接口可用性；
- UI 可以稳定显示“引用全局/取消全局”；
- 平台能在 Runtime 失败时保留可重试状态；
- 不暴露 Runtime 内部 Registry 数据给平台查询接口。

### 2. 通过应用服务协调远程 Runtime 与领域变更

新增 Global Skill 编排服务，负责安全物化当前 ZIP、调用 Global gateway 和更新领域状态。`SkillResourceService` 的停用、驳回、当前版本切换、上传同名新版本和删除路径在修改前调用统一的 `cancelIfReferenced` 钩子。

远程注销失败时不继续原操作。这样虽然会暂时阻塞停用或版本变更，但能保持“平台不可用状态不会继续留在 Runtime Global Registry”的强不变量。远程调用不放在循环中；模板多个 Skill 使用 Runtime 支持的批量 Session 请求。

### 3. 使用确定性共享目录物化 Skill 包

新增 `GlobalSkillSourceProvisioner`，从 `SkillFileStorage.open` 读取当前版本 ZIP，使用与工作区下发相同的 Zip Slip 和边界校验，并写入：

```text
${nexum.skill.global-root}/{platformId}/{skillId}/v{resourceVersion}/
```

先写入同级临时目录，校验完成后原子移动到目标目录。Runtime 收到的 path 是该目录的绝对路径；平台对象 Key、ZIP 内容和内部路径不出现在 API 响应或日志中。

### 4. 分离 Global 与 Session gateway

将现有 `NexumSkillGateway` 拆分为职责明确的 Global 和 Session 操作接口：

- Global：`POST /api/nexum/skills/register`，body `{name,path}`；`DELETE /api/nexum/skills/{name}`；
- Session：Session 创建 body 的 `sessionSkills`，已有 Session 使用 `POST /api/nexum/session/{id}/skills`，多个 Skill 一次提交数组。

因为每次模板编辑、切换或上传都会解除全局引用，本次不依赖 Global `PUT` 更新版本；重新引用时重新物化并注册当前版本。

### 5. 模板 Skill 在 Session 创建边界注入

`ProjectTemplateSessionProvisioner` 继续负责从项目快照恢复 Skill 文件，但不再调用 Global register。新 Session 将已解压的 `name/path` 放入 `NexumSessionRequest` 的私有能力字段，由 `HttpNexumSessionGateway` 在创建请求中传入 `sessionSkills`；已有 Session 则在更新 Prompt 后调用批量 Session Skill POST。

Session 请求失败时保留现有项目可重试状态。对无 Skill 模板不发送空的或多余的 Skill 请求。

### 6. 对外 API 使用独立引用路由与资源锁

新增：

```text
POST   /api/v1/skills/{id}/global
DELETE /api/v1/skills/{id}/global?version={resourceLockVersion}
```

两个接口返回完整 `SkillResponse`，从而让前端直接更新卡片。引用接口只接受当前资源版本；取消接口对已取消状态幂等。所有操作沿用 Skill 管理权限、平台隔离、统一错误 envelope 和审计记录。

### 7. 错误与日志边界

新增稳定的 Skill Global 业务错误码，区分“条件不满足”和“Runtime/共享目录不可用”。Runtime HTTP 日志只记录目标、HTTP 方法、状态、Session/Skill 名称（必要时脱敏）和耗时；失败日志不记录响应 body、ZIP 内容、token 或绝对服务器路径。

## Risks / Trade-offs

- [远程 Runtime 与数据库不是分布式事务] → 远程成功后才提交数据库；数据库提交失败时保留可重试操作，并在后续补充启动/管理端 reconciliation，而不是把失败误报为成功。
- [Runtime 共享目录与 Spring 进程不可见] → 启动配置显式要求 `NEXUM_GLOBAL_SKILL_ROOT` 与 Runtime 共享同一可读目录；物化前校验目录可写。
- [停用或编辑可能被 Runtime 故障阻塞] → 这是保持全局安全不变量的有意取舍；返回稳定 503 和 trace ID，前端保留原状态并允许重试。
- [旧项目测试依赖旧 gateway 方法] → 先更新 gateway 契约和测试，再更新模板编排，确保不会留下旧 `register(address)` 调用。
- [多个平台共用 Runtime 时名称冲突] → 当前方案按私有实例单平台部署；共享实例场景需在后续引入稳定的名称命名空间和迁移策略。

## Migration Plan

1. 先部署数据库迁移，`global_referenced` 默认 `false`，现有 Skill 不会被误认为已注册 Global。
2. 部署 Runtime gateway 兼容代码和共享目录配置。
3. 部署模板 Session Skill 流程；旧模板已经创建的 Session 不回填 Global 状态，新重试按 Session 私有绑定恢复。
4. 部署 Skill 广场接口和前端按钮。
5. 发布后通过已审核且启用的 Skill 执行一次引用、取消、停用和重试验证。

回滚时先关闭前端入口，再回滚平台代码；数据库新增布尔字段保留，旧代码读取默认值不会把现有资源标记为 Global。若 Runtime 已注册但平台回滚，运维需要按 Skill 名称执行一次注销，避免遗留全局能力。

## Open Questions

无。当前行为、作用域、失败策略和部署假设已由用户确认并写入 specs。
