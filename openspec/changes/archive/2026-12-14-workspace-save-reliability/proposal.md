# Proposal

## Why

工作区重命名依赖真实 HTTP API；当本地后端停止、代理不可达或请求长期没有响应时，前端当前没有统一的请求超时与网络错误语义，用户会看到保存操作长时间处于 pending，无法判断下一步。现在需要让这类失败进入可恢复的终态，避免“保存中…”成为永久状态。

## What Changes

- 为真实 HTTP transport 增加统一请求超时，并在超时后中止底层 fetch。
- 将浏览器网络不可达错误转换为稳定的中文 API 错误，避免直接显示 `Failed to fetch`。
- 保持调用方现有的 `try/catch/finally` 生命周期，使重命名弹窗在成功、失败、超时和网络断开时都恢复可操作状态并保留输入。
- 为超时和网络不可达补充传输层回归测试，覆盖请求中止与错误语义。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `workspace-resource-management`: 重命名失败不仅要保留输入和允许重试，还必须在服务不可达或请求超时后停止 loading 并给出可理解的错误。

## Impact

- 影响 `frontend/src/api/http-transport.ts` 及其单元测试。
- 影响所有使用真实 HTTP transport 的前端 API 请求；SSE、Mock transport 和后端公开路由不变。
- 不修改数据库、工作区名称接口契约或用户已有页面布局。
