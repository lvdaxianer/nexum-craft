# Design

## Context

See `proposal.md` for the user-facing motivation and the two spec deltas for the required behavior. 当前 `HttpNexumSessionGateway` 把 Runtime 的 `NEXUM_SESSION_NOT_FOUND` 转成普通 `DELIVERY_NEXUM_UNAVAILABLE`，因此 `SessionBindingService` 无法区分“Runtime 不可用”和“平台绑定漂移”。

平台绑定已有 JPA `@Version` 版本字段，但现有恢复流程只更新 Runtime 侧 Prompt/Skill，不会替换缺失的 `session_id`。恢复还必须复用 `ProjectTemplateSessionProvisioner`，以保持现有模型同步、Prompt 渲染和模板 Skill 注入行为。

## Goals / Non-Goals

**Goals:**

- 仅识别精确的 `404 + NEXUM_SESSION_NOT_FOUND` 为可恢复数据漂移。
- 用同一工作区上下文创建替代 Session，并以条件更新保证单个工作区最终只有一个有效绑定。
- 创建失败、绑定失败或并发落败时保留可用绑定语义，并尽力删除孤儿 Runtime Session。
- 通过单元测试固定成功恢复、非目标错误、并发赢家和失败清理行为。

**Non-Goals:**

- 不改变 Runtime 启动、自检、认证、模型同步或公开 API 路由。
- 不迁移历史消息；缺失 Session 没有可读取的 Runtime 历史，本次恢复从新 Session 的事件序号 `0` 开始。
- 不在浏览器端重建 Session，也不改变前端错误展示协议。

## Decisions

### 1. Use a typed missing-session exception at the gateway boundary

`HttpNexumSessionGateway` 在检测到精确的缺失错误时抛出 `NexumSessionMissingException`，并让现有 `ProjectException` 透传机制保留该类型。这样业务层可以只对一个明确的 Runtime 错误恢复，不会把超时、401、数据库故障或模型同步失败误判为数据漂移。

备选方案是让服务层解析 `ProjectException.details.reason`；该方案依赖文案、容易误捕获，故不采用。

### 2. Recreate through the existing provisioner

`SessionBindingService.reconcile` 先按原流程更新已有 Session；只有捕获 `NexumSessionMissingException` 时，才调用同一份 `NexumSessionRequest` 和 `PreparedCapabilities` 的空 `existingSession` 分支。该分支复用现有模型同步、服务端 Prompt 渲染、Session Skill 创建和 token-usage 激活。

备选方案是在 `SessionBindingService` 直接调用 `NexumSessionGateway.getOrCreate`；这会绕过模板 Skill 编排并产生行为分叉，故不采用。

### 3. Use compare-and-set binding replacement

Runtime 新 Session 创建成功后，Repository 以 `(platform_id, workspace_id, status=ACTIVE, expected_session_id)` 为条件执行一次更新：写入新 Session ID、将 `last_event_sequence` 归零并递增 `version`。更新成功后重新读取绑定；更新行数为零表示另一请求已经赢得恢复，当前请求删除自己创建的 Session 并返回当前绑定。

这比先修改实体再依赖 JPA 乐观锁更适合本流程：Runtime 创建发生在数据库写入之前，条件更新可明确识别并发落败者，也能在同一个事务内避免继续使用已清空的实体缓存。删除孤儿 Session 是尽力操作，清理失败不覆盖已经确定的并发赢家。

### 4. Preserve stable retryable failures

替代 Session 创建阶段继续沿用现有 Gateway 错误映射。条件更新的数据库异常会先尽力清理新 Session，再转换为 `DELIVERY_NEXUM_UNAVAILABLE` 并说明恢复失败可重试；原绑定不会被主动删除或标记为损坏。

## Risks / Trade-offs

- [Risk] Runtime 创建成功但平台数据库更新前进程中断，可能留下孤儿 Session → 后续恢复只会替换平台绑定；本次请求范围内对失败路径执行尽力删除，后续再由现有 Runtime 管理清理机制处理极少数残留。
- [Risk] 两个请求同时发现缺失并分别创建 Session → 条件更新只有一个请求能匹配旧 Session，落败请求删除其替代 Session并返回赢家绑定。
- [Trade-off] 恢复后的 Session 从事件序号 `0` 开始且不迁移历史 → 这是 Runtime 持久化中原 Session 已不存在时唯一可验证的兼容语义，平台不会伪造历史。

## Migration Plan

无需数据库 schema migration。发布后第一次加载命中缺失 Session 时按上述流程自动恢复；若创建或绑定失败，原绑定保持不变，用户可通过现有重试入口再次触发。

回滚只需回滚应用代码；已成功替换的绑定指向新 Session，回滚不会恢复已丢失的旧 Runtime Session。
