# Proposal

## Why

会话列表中的归档和永久删除目前主要依赖逐条操作，用户面对多条历史会话时需要重复确认，且前端现有“批量删除”会为每个会话分别发起请求。现在需要提供受平台和操作者范围保护的真正批量操作，降低操作成本并避免 N+1 请求放大。

## What Changes

- 为活动会话增加当前页多选和批量归档入口。
- 为归档会话统一提供当前页多选和批量永久删除入口。
- 增加服务端批量归档、批量删除接口，限制批量大小并逐项返回成功与失败结果。
- 批量操作在服务端统一执行平台、操作者和会话状态校验，不允许跨范围 ID 混入。
- 批量删除沿用单条永久删除语义，保留 Runtime 会话、受控工作区和平台元数据清理边界。
- 前端增加批量确认、请求中禁用、部分失败反馈和成功后增量移除；失败项保留在列表中以便重试。
- 更新会话能力规格、REST 接口文档和自动化测试。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/quick-session-mode`：扩展会话归档管理和永久删除，支持批量操作及部分失败恢复。

## Impact

- 后端 `ConversationSessionController`、`ConversationSessionService`、会话仓储和请求/响应 DTO。
- 前端会话列表、会话 Store、快速会话 API 和会话页文案/交互测试。
- `apis/session-management.md` 与 `openspec/specs/platform/quick-session-mode`。
- 不新增外部依赖；批量删除需要继续经过现有 Runtime 与受控工作区清理边界。
