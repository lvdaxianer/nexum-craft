# Design

## Context

See `proposal.md` for the observed idle-session failure. 当前 `ApiClient` 已经维护内存 Access Token，并用 `refreshPromise` 合并并发 401；Nexum SDK 和 Chat Protocol adapter 则通过 `createAuthenticatedFetch` 直接调用浏览器 Fetch，因此没有进入这条恢复链路。后端 Refresh Cookie、轮换策略和 Nexum 持久化 Session 均已存在，不需要改变。

## Goals / Non-Goals

**Goals:**

- 让所有通过 `createAuthenticatedFetch` 发出的 Nexum 请求在 Access Token 过期后共享平台 Refresh 流程。
- 保证一个请求最多自动重试一次，多个并发 401 只产生一次 Refresh 请求。
- 覆盖 JSON 请求和 SSE 初始连接/重连请求，并保留原请求的 URL、方法、请求体、取消信号和非认证请求头。
- 刷新失败时返回原始 401，让现有 Auth Store 清理登录态，不伪造 Nexum Session 失效或创建新会话。

**Non-Goals:**

- 不延长后端 Access Token、Refresh Token 或 Nexum Runtime Session 的 TTL。
- 不在页面空闲期间增加定时心跳或后台轮询。
- 不修改 Nexum SDK、Runtime 协议、后端 Controller 或数据库结构。

## Decisions

### 1. 在平台认证 Fetch 边界统一处理

`createAuthenticatedFetch` 负责：读取当前 Access Token、发起请求、仅对 401 调用 `apiClient` 的共享刷新入口，并使用新 Token 重试一次。这样 Session、Delivery、权限策略和 SSE 都自动获得一致行为。

备选方案是分别在 `session/api.ts`、`delivery.api.ts` 和 Chat Surface 组件中补重试；该方案会重复处理刷新竞态，且容易遗漏 SSE 或权限请求，因此不采用。

### 2. 暴露 ApiClient 的单飞刷新入口

`ApiClient` 新增一个面向认证边界的公开方法，内部仍复用现有 `refreshPromise`。Nexum Fetch 不直接调用 `refreshRequest`，避免绕过 Auth Store 的用户状态更新、Refresh Cookie 轮换和失败清理。

### 3. 失败时保留原始响应并限制重试

只有首次响应为 401 且当前请求确实带有平台 Access Token 时才尝试刷新。刷新返回空值或抛错时返回首次 401；刷新成功后只发起一次重试，重试仍为 401 时直接返回，避免无限循环和 Refresh Token 重放风险。

### 4. 用单元测试验证边界

在 `nexum-adapter.spec.ts` 验证成功刷新、并发请求单飞、刷新失败和新 Token 重新注入；保留既有权限请求与 SSE URL 测试。`client.spec.ts` 验证公开刷新入口仍共享同一 Promise。测试使用 stub fetch，不依赖真实后端或 Token 值。

## Risks / Trade-offs

- [请求体不可重放] 某些自定义 Fetch 调用可能携带不可重放的流式 body；Nexum 当前 prompt/权限请求使用可重放的 JSON body，SSE 无请求体。实现不改变非 Nexum 调用方。
- [刷新失败的用户体验] 首次操作仍会收到失败结果，但 Auth Store 会清理登录态；界面保留现有输入和登录恢复路径，不自动新建会话。
- [并发刷新窗口] 共享单飞 Promise 依赖现有 Auth Store 在应用初始化时注册 handler；未初始化时不刷新并返回原始 401，符合未认证边界。

## Migration Plan

前端发布后无需数据库或后端迁移。部署后闲置超过 Access Token TTL 的 Nexum 请求会自动走 Refresh Cookie；回滚只需回滚前端版本，不影响已轮换的服务端会话。
