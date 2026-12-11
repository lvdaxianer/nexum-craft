# Proposal

## Why

平台 Access Token 默认 15 分钟过期，但 Nexum Chat Protocol 请求绕过统一 API Client，直接使用原生 `fetch` 携带旧 Token。用户闲置后再次发送消息、重连 SSE 或操作权限策略时会收到 `401 SESSION_INVALID`，页面误显示为 Nexum 会话失效，尽管服务端持久化的 Nexum Session 仍然可恢复。

## What Changes

- 为 Nexum bridge 的统一认证 Fetch 增加一次性的 401 自动刷新与重试。
- 让工作区 Session、Delivery Session 的 prompt、历史/状态、SSE 订阅和权限策略请求共享平台现有的单飞 Refresh Token 流程。
- 刷新成功后使用新 Access Token 重试原请求；刷新失败时保留原始认证错误，交由现有登录态清理和界面恢复流程处理。
- 增加成功刷新、并发 401 单飞、刷新失败和 SSE/权限请求复用新 Token 的前端单元测试。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: Nexum Chat Protocol 的平台认证请求在 Access Token 过期后可自动刷新并重试一次。
- `platform/frontend-auth-integration`: 浏览器端受保护请求在短期 Access Token 过期但 Refresh Cookie 有效时可无感恢复。

## Impact

- 主要影响 `frontend/src/api/client.ts`、`frontend/src/api/nexum-adapter.ts` 及其测试。
- 不改变后端认证接口、Refresh Cookie 策略或 Nexum Runtime 数据模型。
- 不新增依赖，不改变外部 API 路径；只补齐已有 Refresh API 在 Nexum 请求边界的复用。
