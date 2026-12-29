# Proposal

## Why

平台数据库仍保留工作区绑定，但 Runtime 持久化边界中对应的 Session 可能因 Runtime 数据恢复、清理或历史迁移而缺失。当前实现把这种可恢复的数据漂移统一报告为“Runtime 不可用”，导致用户只能看到失败页面，无法继续使用工作区。

## What Changes

- 将 `NEXUM_SESSION_NOT_FOUND` 识别为独立的、可恢复的 Runtime Session 丢失场景。
- 在确认 Session 丢失后，使用原工作区上下文、模型、Prompt 和 Skill 配置创建替代 Session，并原子更新平台绑定。
- 使用绑定版本控制并发恢复，避免重复点击或并发请求产生多个有效绑定；失败时保留原绑定并提供稳定的可重试错误。
- 保持 Runtime 未启动、认证失败、数据库不可达、模型配置失败等非 Session 丢失错误的现有失败语义。
- 更新会话加载规格、持久化对齐规格和后端测试，覆盖恢复成功、非恢复错误、并发恢复和恢复失败场景。

## Capabilities

### New Capabilities

无。本变更扩展已有 Runtime 会话恢复能力，不新增独立能力边界。

### Modified Capabilities

- `platform/runtime-persistence-alignment`: 明确的 `NEXUM_SESSION_NOT_FOUND` 允许自动重建并更新绑定；其他持久化不一致仍保持安全失败。
- `platform/nexum-runtime-bridge`: Runtime Session 丢失时允许在受控恢复路径创建替代 Session，同时保持同一平台工作区的唯一有效绑定。

## Impact

- 后端 Runtime Gateway、工作区 Session Binding 聚合和持久化 Repository。
- 工作区会话恢复 API 的成功/失败行为；不新增公开路由，不改变鉴权边界。
- Nexum Runtime 数据库中的新 Session 创建和失败时的孤儿 Session 清理。
- 受影响的后端单元测试、集成测试及 OpenSpec 规格。
