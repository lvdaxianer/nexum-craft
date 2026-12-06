# Proposal

## Why

云端工作场景要求 Nexum 会话、消息和事件在 Runtime 重启、页面刷新和换设备后仍可恢复；当前 Runtime 仍使用本地 SQLite，无法与平台的 PostgreSQL 持久化边界一致。同时，前端将相对 bridge 路径直接交给 Nexum beta4 客户端，SSE 恢复时构造 URL 失败，导致会话停在“Agent 正在回复”。

## What Changes

- Runtime 使用 Nexum beta4 提供的 PostgreSQL Persistence，启动时校验数据库连接和 schema migration。
- 用环境变量配置 Runtime 数据库连接、连接池和超时；缺少数据库连接配置时快速失败。
- 保留测试可控的存储注入方式，不删除现有 SQLite 文件或自动清理历史数据。
- Session 和 Delivery 两条前端 Nexum bridge 链路统一生成绝对 URL，保证 REST、SSE 重连和事件订阅都可用。
- 增加 Runtime 配置、URL 解析和跨重启恢复的回归测试，并更新启动文档和协议说明。

## Capabilities

### New Capabilities

- `platform/runtime-persistence`: Nexum Runtime 使用可配置 PostgreSQL 持久化，并在启动时完成连接与 schema 就绪检查。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 会话恢复和事件续传必须基于 PostgreSQL 持久化，且前端 bridge URL 必须满足 Nexum 客户端的绝对 URL 契约。

## Impact

- 影响 `nexum-runtime` 工厂、启动配置、运行时 README 和 Spring Boot Runtime 协议文档。
- 影响 Session 与 Delivery 前端 Nexum adapter 的 URL 构造及测试。
- 依赖 `nexum-ai@0.1.0-beta.4` 的 `persistence/postgres` 导出和 `postgres` 驱动。
- 需要本地或部署环境提供 PostgreSQL 数据库；不修改 Spring 业务表和既有 SQLite 文件。
