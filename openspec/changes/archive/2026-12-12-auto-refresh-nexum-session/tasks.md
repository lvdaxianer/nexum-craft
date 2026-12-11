# Tasks

## 1. Nexum 认证请求自动续期

- [x] 1.1 **实现共享认证 Fetch 与测试**：模块负责人 `frontend-auth-boundary`；范围仅限 `frontend/src/api/client.ts`、`frontend/src/api/nexum-adapter.ts` 及对应 `*.spec.ts`，不修改后端认证接口、Nexum SDK、Runtime 或无关页面；先为成功刷新、并发 401 单飞、刷新失败和新 Token 重试写 RED 测试，再实现 ApiClient 单飞刷新公开入口与 Nexum Fetch 一次性 401 重试；验证 `npm run test:unit -- --run src/api/client.spec.ts src/api/nexum-adapter.spec.ts`、`npm run typecheck` 和 `npm run build`，并确认既有 SSE/权限请求测试继续通过。采用直接主 agent 执行，因为这是一个共享前端认证边界的小范围变更，单一 owner 可避免多个 agent 同时修改 `ApiClient`/adapter；交付证据包括测试输出、构建输出、变更 diff 和无 Token 泄露检查。

## Workflow follow-up

- 运行 OpenSpec 严格校验、实现一致性验证、前端交互与代码审查，并修复审查发现。
- 完成 per-task audit 后标记 1.1，按项目 Conventional Commit 规范提交并合并回 `develop`。
- 全部验证通过后归档 `auto-refresh-nexum-session`，确认集成分支包含变更。
