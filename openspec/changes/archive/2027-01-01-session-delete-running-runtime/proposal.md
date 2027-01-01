# Proposal

## Why

归档会话中的 Runtime 任务仍在运行时，永久删除直接调用 Runtime DELETE 会被拒绝，导致批量删除全部失败。用户已明确确认删除时可以停止运行中的任务，因此删除流程需要先取消活动执行，再完成资源清理。

## What Changes

- 永久删除归档会话前，平台先请求 Runtime 取消该会话中仍在运行的执行。
- 取消后继续删除 Runtime 会话，并保留工作区、快照和平台元数据的现有清理顺序与可重试语义。
- 取消和删除操作保持幂等：Runtime 会话已不存在或执行已结束时，重复操作不应阻塞后续清理。
- 永久删除确认文案明确告知用户，删除运行中的归档会话会停止其后台任务。
- 增加 Runtime 网关、会话清理编排和批量删除的回归测试，覆盖活动执行、重复删除及失败重试场景。

## Capabilities

### New Capabilities

### Modified Capabilities

- `platform/quick-session-mode`: 永久删除归档会话时，允许先停止活动 Runtime 执行，并在停止后完成 Runtime、工作区和平台记录清理。

## Impact

- Spring 后端 Runtime 网关与会话清理编排服务。
- 归档会话批量删除接口复用现有服务逻辑，不新增外部路由。
- 会话删除确认文案及相关前端交互状态。
- Runtime HTTP 调用次数增加一次取消请求；取消失败、超时和 Runtime 不可用仍需返回稳定的可重试错误。
