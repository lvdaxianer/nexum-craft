# Design

## Context

平台模型配置已经持久化总上下文长度，且 Runtime 模型同步协议会校验该容量。当前会话网关只转发访问地址、模型标识、能力和凭据，导致 Runtime 返回容量缺失错误，随后被平台包装成 Runtime 不可用。

## Goals / Non-Goals

**Goals:**

- 在现有模型同步请求中传递持久化的 `contextWindow`。
- 用请求契约测试覆盖文本与多模态模型，防止字段再次遗漏。

**Non-Goals:**

- 不改变模型配置的数据结构、权限模型或用户/平台资源边界。
- 不修改 Runtime 服务的协议实现或前端错误文案。

## Decisions

- **复用模型配置中的上下文长度。** `ModelConfiguration.contextWindow` 是新增模型时已校验并保存的权威值，直接映射为 Runtime 模型同步请求的 `contextWindow` 字段；不在会话创建时重新推断或读取环境变量。
- **在现有同步边界修复。** 只修改 Spring 到 Runtime 的模型 upsert 请求，并在同一网关测试中断言实际 JSON。这样可覆盖文本与多模态同步，同时保持凭据仍由服务端解密后发送。
- **不新增前端或 Runtime 兜底。** 缺字段是平台请求构造的契约缺口，增加第二套默认容量会掩盖错误配置并可能导致上下文预算不一致。

## Risks / Trade-offs

- [Risk] 历史数据可能存在无效上下文长度，Runtime 仍会拒绝同步 → 继续复用现有模型配置校验与稳定错误路径，不为本修复引入静默默认值。
- [Risk] 请求字段名与 Runtime 协议不一致会继续产生 400 → 使用 Runtime 已验证的 `contextWindow` 字段，并用真实 Runtime 冒烟验证。

## Migration Plan

无需数据库迁移。部署后新建会话会使用现有模型记录中的上下文长度；回滚仅需恢复网关代码，模型数据无需变更。
