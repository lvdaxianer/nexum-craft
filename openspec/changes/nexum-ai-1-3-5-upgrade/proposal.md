# Proposal

## Why

上游 `nexum-ai` 已发布 `1.3.5`，修复 ChatSurface 实时消息与分页历史合并时的顺序倒置、历史索引丢失和重复绑定问题。当前项目的前端与独立 Runtime 分别锁定在 `1.3.3` 和 `1.3.4`，无法同时获得该修复，且版本与现有 Runtime 规格声明不一致。

## What Changes

- 将 `frontend` 与 `nexum-runtime` 的 `nexum-ai` 精确依赖统一升级到 `1.3.5`。
- 更新两个模块的 lockfile，确保安装结果解析到同一版本。
- 保留现有平台桥接、Runtime 组合和前端适配器边界，仅接收上游补丁版本的兼容修复。
- 通过 Runtime 单元测试、前端类型检查/单元测试和生产构建验证升级不会破坏现有集成。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 将运行时与前端的 Nexum 版本锁定要求从 `1.3.1` 更新为 `1.3.5`，并保留现有会话恢复与 ChatSurface 协议边界。

## Impact

- 依赖声明：`frontend/package.json`、`frontend/package-lock.json`、`nexum-runtime/package.json`、`nexum-runtime/package-lock.json`。
- 规格：`openspec/changes/nexum-ai-1-3-5-upgrade/specs/platform/nexum-runtime-bridge/spec.md`。
- 受影响系统：前端 ChatSurface、Bun Runtime、npm 安装解析及当前部署文档中的版本说明；不修改 Spring Boot API 契约和数据库结构。
