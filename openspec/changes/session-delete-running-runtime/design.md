# Design

## Context

当前永久删除由会话清理编排器先调用 Runtime DELETE，再删除受控工作区；Runtime 为保护活跃执行，会在会话仍运行时拒绝 DELETE。Runtime 同时提供 POST `/api/nexum/session/{id}/cancel`，并对已结束状态返回幂等成功、对不存在会话返回 404。

## Goals / Non-Goals

**Goals:**

- 让单个删除和批量删除共用同一条“停止执行 → 删除 Runtime → 清理本地目录”的顺序。
- 让取消和删除具备可重试、可重复调用的边界，不把 Runtime 原始响应泄露给平台 API。
- 保持现有批量逐项结果、归档权限校验和成功后移除平台记录的行为。

**Non-Goals:**

- 不修改 Runtime 服务实现、数据库结构或批量删除 API 路由。
- 不在删除失败时自动重试外部请求；用户重试仍是现有恢复入口。
- 不改变活动会话的归档、恢复和聊天写入策略。

## Decisions

### 1. 在 Runtime 网关增加显式取消操作

`NexumSessionGateway` 增加 `cancel(sessionId)`，HTTP 实现调用 Runtime 的 POST cancel 路由。取消接口只接受服务端持有的 Runtime 会话标识，沿用现有 Runtime token、超时和稳定业务异常边界。404 视为幂等成功；其他非 2xx 统一转换为 Runtime 不可用/可重试错误。

备选方案是让 DELETE 网关在收到 409/500 后自行解析响应并重试取消。该方案把编排职责隐藏在 DELETE 中，难以区分“已停止”和“无法停止”，也不能让清理编排测试明确验证顺序，因此不采用。

### 2. 清理编排严格按取消、删除、本地清理顺序执行

`DefaultConversationSessionRuntimeProvisioner.cleanup` 在有 Runtime Session ID 时先调用 `cancel`，成功后调用 `delete`；取消失败时不继续调用 DELETE，避免重复触发 Runtime 的活跃执行保护。受控工作区仍沿用现有本地清理和错误优先级，平台元数据只会在整个 cleanup 成功后删除，因此失败可以通过原会话记录重试。

Runtime 已结束或已不存在时，cancel/delete 的幂等响应允许流程继续；重复删除不会创建资源，也不会因已清理资源再次失败。

### 3. 前端只更新风险确认，不重写批量动作

单个和批量删除复用现有确认弹窗与请求中禁用机制，仅将中英文说明补充为“运行中的后台任务会被停止”。批量结果仍以服务端返回的 `successIds` 和 `failed` 为准，成功项立即从当前列表移除，失败项保留以便重试。

## Risks / Trade-offs

- [取消请求增加一次 Runtime 往返] → 复用现有 30 秒请求超时和稳定错误转换；删除只在取消成功后发送，避免无效 DELETE。
- [取消与删除之间存在短暂竞态] → 两个调用在同一清理流程中串行执行；若删除仍被 Runtime 拒绝，保留平台记录并返回可重试失败。
- [本地工作区可能先于 Runtime 成功清理] → 沿用现有 cleanup 的本地补偿策略；平台会话记录不会被删除，重试时 Runtime 操作保持幂等。
- [取消非活动/未知状态返回冲突] → 不吞掉该错误，批量结果只标记当前项失败，其他会话继续处理。

## Migration Plan

无需数据迁移。部署后新请求自动使用 cancel → delete 顺序；旧的归档记录可直接重试永久删除。回滚只需回滚应用版本，已取消但未删除的 Runtime 会话仍由原有删除路径处理。
