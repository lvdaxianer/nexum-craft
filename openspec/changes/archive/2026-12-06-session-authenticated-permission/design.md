# Design

## Context

平台已经通过 `ApiClient` 保存登录后的内存 Access Token，Session 和 Delivery 的普通 Nexum 请求也使用自定义 `authenticatedFetch`。部分已安装的 `nexum-ai` 构建在权限模式辅助方法中直接使用全局 `fetch`，导致权限策略请求遗漏认证头。工作区页面还会在业务 adapter 注入前挂载 Chat Surface，使组件使用默认 `127.0.0.1:4097` 地址发起一轮无效请求。

## Goals / Non-Goals

**Goals:**

- 让权限模式读取、删除和创建策略与历史、状态、消息、事件请求使用同一平台认证边界。
- 让云端聊天组件只在真实 adapter 可用后初始化，消除默认 Runtime 连接失败。
- 保留现有同源 bridge、Access Token 生命周期、消息幂等键和 SSE 恢复行为。

**Non-Goals:**

- 不修改后端 Controller、认证协议、数据库或 Nexum Runtime。
- 不直接修改 `node_modules` 或升级 `nexum-ai`。
- 不改变权限模式的业务语义和 UI 文案。

## Decisions

### Shared authenticated adapter boundary

新增前端共享 helper，内部创建带认证 `fetch`，并显式实现 `loadPermissionMode` 与 `applyPermissionMode` 的权限策略请求。这样绕开第三方 adapter 辅助方法对全局 `fetch` 的错误假设，同时保持其余 Chat Protocol 方法和错误处理不变。

Session 与 Delivery 仅负责提供 bridge URL 和消息幂等键前缀；所有权限策略请求的认证逻辑集中在 helper，避免两个业务模块继续漂移。

### Adapter readiness controls mounting

`AgentChatSurface` 把 adapter 就绪作为自定义元素的渲染条件，并通过 DOM property 在元素连接前注入 adapter。Session binding 成功但 adapter 尚未创建时只显示等待状态；adapter 就绪后才挂载并初始化一次，避免默认 client 先启动。

### Verification boundary

先以 Vitest 回归测试证明权限策略的请求头和 adapter 未就绪状态，再运行完整前端单元测试、类型检查和构建。最后在真实开发服务器上登录并进入已有云端会话，检查权限面板请求返回 200、无 401 和无 4097 连接失败。

## Risks / Trade-offs

- 第三方库未来修复其 fetch 注入后，helper 仍然提供稳定的应用认证边界，减少对依赖内部实现的耦合。
- Session 页面会在 adapter 创建完成前短暂显示会话恢复中的空白区域；该等待时间只覆盖一次受控 API 请求，避免向错误 Runtime 发起不可恢复请求。

## Migration Plan

无需数据库迁移或配置迁移。前端重新加载后，登录并打开云端会话即可使用新的认证 adapter；已存在的会话绑定和权限策略不变。

## Open Questions

无。

## Task Boundary and Dispatch

### T1：修复会话认证边界

- 模块 agent：前端 Nexum 会话认证维护者
- 主责：实现共享认证 adapter、接入 Session/Delivery、控制 Chat Surface 挂载时机，并维护 focused regression tests
- 允许修改：`frontend/src/api/nexum-adapter.ts`、`frontend/src/api/nexum-adapter.spec.ts`、`frontend/src/components/chat/AgentChatSurface.vue`、`frontend/src/components/chat/AgentChatSurface.spec.ts`、`frontend/src/modules/session/api.ts`、`frontend/src/modules/session/api.spec.ts`、`frontend/src/modules/session/pages/SessionWorkbenchPage.vue`、`frontend/src/modules/session/pages/SessionWorkbenchPage.spec.ts`、`frontend/src/modules/delivery/api/delivery.api.ts`、`frontend/src/modules/delivery/api/delivery.api.spec.ts`，以及本 change 的 OpenSpec/design 文件
- 范围外：后端 Controller、认证服务、数据库、Runtime 进程、第三方 `node_modules`、用户已有未提交改动
- 依赖：`apiClient.getAccessToken()`、`nexum-ai/client` 的 permissionPolicy API、现有同源 bridge URL
- focused verification：`npm run test:unit -- src/api/nexum-adapter.spec.ts src/modules/session/api.spec.ts src/modules/session/pages/SessionWorkbenchPage.spec.ts src/modules/delivery/api/delivery.api.spec.ts`
- broader verification：`npm run test:unit -- --run`、`npm run typecheck`、`npm run build`，以及真实浏览器登录后进入工作区会话并检查权限策略请求
- 交接证据：测试先以 RED 证明权限请求缺少认证或组件过早挂载，再以 GREEN 证明请求头、策略切换和 adapter 就绪挂载均正确；最终提供浏览器网络请求与控制台无 401/4097 的记录
- 直接执行原因：共享 helper 同时被 Session 与 Delivery 使用，任务规模小且修改边界重叠；单一主 agent 可保持认证实现和测试同步，避免代理合并冲突。
