# Proposal

## Why

当前 Delivery 工作台已经完成了从需求分析到部署验收的前端交互原型，但轮次、阶段、产物、审核和部署结果仍停留在前端内存中，刷新页面即丢失，也无法与真实 Agent Runtime 和 Spring Boot 权限边界协作。

现在需要建立一条可持久化、可恢复、可审核的最小端到端链路，让用户从需求文档开始，经过 PRD、OpenSpec、研发、测试，最终完成测试环境部署与验收。

## What Changes

- 新增平台范围的 Delivery 交付轮次、原始需求材料、阶段运行、产物版本、审核和部署验收契约。
- 将阶段推进和审核状态迁移到 Spring Boot + PostgreSQL，禁止前端直接决定阶段跳转。
- 将 Nexum Session 与 Delivery 轮次绑定，使用 Nexum Runtime 的 Session、Message、Execution 和 Event 持久化能力。
- 在 Nexum Runtime 实例化时注入当前平台选定的模型配置，不能依赖会话创建后的临时默认值。
- 接入真实 HTTP/SSE 会话协议，替换 Delivery 页面当前的内存 Mock Chat Adapter。
- 提供最小测试环境执行链：固定 Workspace 中的代码变更、测试命令、部署命令、健康检查和验收报告。
- 保留前端现有六阶段工作台交互，并将其切换为 API 驱动、刷新可恢复的状态。

## Capabilities

### New Capabilities

- `platform/delivery-workflow`: 覆盖需求材料、交付轮次、六阶段产物、版本、人工审核、测试证据、部署和验收状态。
- `platform/nexum-runtime-bridge`: 覆盖 Delivery 轮次与 Nexum Session 绑定、模型配置注入、HTTP/SSE 会话协议和运行事件关联。

### Modified Capabilities

无。

## Impact

- Spring Boot 新增 Delivery 领域、Controller、Service、Repository 和 Flyway migration。
- `apis/delivery.md` 新增对外 REST 契约；公共 API 继续复用现有认证、平台隔离、traceId 和错误响应。
- 前端 `frontend/src/modules/delivery/**`、工作区需求材料入口和 Nexum Chat Surface 接入真实 API。
- 新增 Nexum Bridge 运行配置、模型选择和测试环境部署配置；Nexum Runtime 使用独立 Bun 服务与 SQLite 持久化。
- 代码变更、测试和部署执行限定在固定测试 Workspace，不开放客户端任意 shell 命令。
