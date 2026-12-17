# Design

## Context

当前 `frontend` 和 `nexum-runtime` 都直接依赖 `nexum-ai@0.4.0-beta.1`。Runtime
已经通过 `pluginRoots` 扫描本地 `token-usage` Plugin，并手动组合 PostgreSQL
Persistence、模型配置和 OpenAI-compatible ModelPort。Spring Bridge 对带 Session
标识的 Chat Protocol 路径做统一鉴权和转发，前端通过同源 Chat Protocol adapter
访问它。

`nexum-ai@1.0.1` 保留这些公开入口，并新增
`nexum-ai/requirement-orchestration`、Plugin Registry sources 和
`automaticLoopPluginIDs`。需求编排 Plugin 被包含在 npm 包中，但不会因为导出
存在而自动执行，必须由宿主显式注册和启用。

## Goals / Non-Goals

**Goals:**

- 两个 JavaScript 子项目统一使用 npm `1.0.1` 并锁定可复现依赖。
- 让本地 Token Usage Plugin 与 npm 内置需求编排 Plugin 共存。
- 对每个新 Prompt 自动启用需求编排，并保持 SubAgent 由 Nexum Runtime 内置负责。
- 保持现有 Spring Bridge、PostgreSQL 表、Session 标识、认证和前端 adapter 契约。
- 用类型检查、构建、后端测试和交付 smoke 验证升级结果。

**Non-Goals:**

- 不把 `nexum-ai` GitHub workspace 源码复制进本项目。
- 不自行实现 SubAgent、Chat Protocol 或需求编排算法。
- 不改变 Spring Bridge 的 URL、鉴权、Session 绑定和事件 checkpoint 语义。
- 不重构为 `createPostgresRuntime`，继续保留当前动态模型同步和显式 Persistence 组合。

## Decisions

### 1. 以 npm `1.0.1` 作为唯一运行时版本

同时更新 `frontend` 和 `nexum-runtime` 的 manifest 与 lock 文件，避免浏览器端
ChatSurface 和服务端 Protocol 类型来自不同 Nexum 版本。选择 `1.0.1` 而不是
GitHub workspace 或旧的 `1.0.0`，因为 `1.0.1` 已将需求编排 Plugin 发布在
`nexum-ai/requirement-orchestration` 子路径中。

### 2. 用公开 Plugin Registry 组合本地和内置来源

Runtime 使用 `createNexumPluginRegistry` 创建一个 Registry，同时加入
`createLocalPluginSource([pluginRoot])` 和
`createRequirementOrchestrationPluginSource()`。这样保留本地 token-usage
扫描能力，并使用 npm 包公开的内置 Plugin，不复制上游源码。

### 3. 显式配置自动 Loop Plugin

Runtime 将 `automaticLoopPluginIDs` 配置为
`["requirement-orchestration"]`。Plugin 仍按 Session 隔离，在
`prompt.received` 阶段执行；分析失败由 Nexum Plugin Runtime 的降级语义处理，
主 Loop 不被阻塞。

### 4. 不修改 Bridge 和前端业务代码

现有 Spring Bridge 使用带 Session ID 的通配路径转发，并保留平台认证；最新
ChatSurface 通过同一 Chat Protocol 事件流接收 Plugin 和 SubAgent 事件。因此
只有在类型检查或 smoke 暴露实际协议变化时才调整 Bridge/前端，默认不扩大变更面。

### 5. 将文档版本说明与实际依赖统一

更新仍引用 `0.1.0-beta.4` 或 `0.2.0-beta.0` 的 Nexum 文档，统一描述当前
`1.0.1`，避免运维和开发按过期版本配置 Runtime。

## Risks / Trade-offs

- [1.0 API 兼容性] beta 到正式版可能产生类型或事件差异 → 先用隔离工作树安装依赖并运行 Runtime/前端类型检查，再运行完整 smoke。
- [Plugin 扫描冲突] 本地和内置来源可能出现重复 Plugin ID → 使用不同 ID（`token-usage` 与 `requirement-orchestration`），并用 Registry/Runtime 测试确认发现结果。
- [编排额外模型调用] 每个 Prompt 默认增加一次分析调用 → Plugin 仅生成当前 Run 临时上下文，失败安全降级；通过既有 Runtime 超时和事件诊断控制影响。
- [锁文件漂移] npm 解析器或 Bun 依赖树变化可能产生非目标升级 → 只提交与两个 `nexum-ai` workspace 相关的 lock 变化，并检查依赖树。

## Migration Plan

1. 在任务分支更新两个 manifest 和 lock 文件到 `1.0.1`。
2. 更新 Runtime Plugin Registry 与自动 Loop 配置。
3. 更新过期版本文档。
4. 运行 Runtime 类型检查、单元测试、前端类型检查/构建、后端测试和 delivery smoke。
5. 若升级后出现不可接受的运行时回归，可回滚到 `0.4.0-beta.1` 的四个依赖文件及 Runtime 配置提交；PostgreSQL schema 版本不变，不需要反向迁移表结构。
