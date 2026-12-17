# Proposal

## Why

Nexum Craft 仍锁定在 `nexum-ai@0.4.0-beta.1`，无法获得当前 npm 正式版的
SubAgent、Plugin Loop Hook、模型适配器和需求编排能力。当前 npm 最新正式版
为 `1.0.1`，需要在保持现有 Spring Bridge、PostgreSQL 持久化和前端会话契约
不变的前提下完成升级。

## What Changes

- 将 `frontend` 与 `nexum-runtime` 的 `nexum-ai` 依赖统一升级到 `1.0.1`，同步
  两个 lock 文件。
- 保留现有 SubAgent、Chat Protocol、PostgreSQL 和 Token Usage Hook 的业务边界，
  通过完整类型检查和端到端 smoke 验证升级兼容性。
- 使用 npm 包公开的 `nexum-ai/requirement-orchestration` 子路径注册需求编排
  Plugin，并配置其在每个新 Prompt 的 `prompt.received` 阶段自动执行。
- 保留本地 `token-usage` Plugin，同时让本地 Plugin 来源和内置需求编排来源
  共存，避免升级后丢失 Token 审计能力。
- 更新 Runtime/API 文档中的过期 Nexum 版本描述。

## Capabilities

### New Capabilities

- `platform/requirement-orchestration`: 在不创建额外平台任务记录的前提下，
  对复杂需求进行结构化拆解，并把编排结果作为当前 Run 的临时上下文交给主
  Coding Loop。

### Modified Capabilities

<!-- 既有 Nexum Bridge、Session 和 Token Usage 需求的对外契约不变，因此不创建
     既有 capability 的 delta spec。 -->

## Impact

- 依赖：`frontend/package.json`、`frontend/package-lock.json`、
  `nexum-runtime/package.json`、`nexum-runtime/package-lock.json`。
- Runtime：`nexum-runtime/src/runtime-factory.ts` 的 Plugin Registry 和自动
  Loop 配置。
- 文档：Nexum 版本和 Runtime 能力说明。
- 验证：Runtime 类型检查、前端类型检查/生产构建、后端测试、Runtime 与
  Spring Bridge delivery smoke。
