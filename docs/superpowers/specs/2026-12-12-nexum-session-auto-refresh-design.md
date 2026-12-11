# Nexum 会话闲置自动续期设计

## 背景

平台 Access Token 默认 15 分钟有效。普通平台 API 已在 401 时通过 `ApiClient` 刷新，但 Nexum SDK 使用的原生 Fetch 只附带当前 Token，导致闲置后 prompt、SSE 和权限策略请求直接收到 `SESSION_INVALID`。

## 方案

在 `createAuthenticatedFetch` 这一条 Nexum 认证边界统一补齐恢复逻辑：首次 401 且存在当前 Access Token 时调用 `ApiClient` 的单飞刷新入口；成功后用新 Token 重试原请求一次；失败或再次 401 则返回原始失败响应。`ApiClient` 内部继续由 Auth Store 负责刷新 Cookie、更新用户摘要和清理失效登录态。

这样工作区 Session、Delivery Session、SSE 初始连接/重连和权限策略请求共享同一套认证行为，不修改 Nexum Runtime、后端认证配置或会话持久化。

## 验收

- Access Token 过期但 Refresh Cookie 有效时，原 Nexum 请求成功完成。
- 并发 401 只触发一次刷新，所有请求分别最多重试一次。
- Refresh Cookie 失效时不循环重试，不创建新 Nexum Session，并进入现有重新登录路径。
- 前端单测和生产构建通过。
