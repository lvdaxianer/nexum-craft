# Proposal

## Why

进入快速会话时，后端使用了当前 Runtime 不支持的集合级 `PUT` 请求，导致个人 Skill 同步返回 503，用户无法进入会话。Runtime 实际提供的是 Session Skill 的 `GET`、批量 `POST` 和按名称 `DELETE` 能力，需要让平台同步逻辑与现行协议一致，并能安全清理平台自己管理的个人 Skill。

## What Changes

- 将个人 Skill 同步从不兼容的集合级 `PUT` 改为 Runtime 支持的 `POST`/`DELETE` 对账流程。
- 在快速会话中持久化最近一次成功同步的个人 Skill 名称集合，用于识别并停用已删除的个人 Skill。
- 保持项目模板 Skill 和其他来源 Skill 不受个人 Skill 同步影响。
- 仅在 Runtime 对账、工作区清理和指纹持久化全部成功后确认新的个人 Skill 版本；失败时保留旧状态并允许重试。
- 更新 Session Skill 网关测试、数据库迁移、OpenSpec 规范和会话 API 文档。

## Capabilities

### New Capabilities

<!-- None: this change modifies the existing Runtime bridge behavior. -->

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 修正个人 Session Skill 的 Runtime 对账契约和失败恢复语义。

## Impact

- Backend: `ConversationSession`、个人 Skill 同步服务、Nexum Skill HTTP 网关及数据库迁移。
- API: 不改变平台同步接口的 URL、请求体或成功响应结构，仅修正其 Runtime 下游实现。
- Runtime: 复用现有 `POST /session/{id}/skills` 与 `DELETE /session/{id}/skills/{name}`，不升级 `nexum-ai` 依赖。
- Documentation and tests: 更新 `apis/session-management.md` 与相关单元测试。
