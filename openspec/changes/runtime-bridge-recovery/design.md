# Design

## Context

平台在 `nexum_session_bindings` 中持久化 Runtime Session ID。Runtime 自身通过 `NEXUM_DATABASE_URL` 读取 Session；两者连接到不同的 PostgreSQL 时，恢复流程会以 404 失败，页面只能显示“Runtime 暂不可用”。自动创建替代 Session 会丢失历史并破坏原绑定，因此本变更只修复持久化边界选择和错误诊断。

## Goals / Non-Goals

### Goals

- 在本地 Runtime 启动时检测显式提供的平台数据库边界是否一致。
- 提供单一、可复制的本地 Runtime 启动入口和文档约定。
- 将 Runtime 的 `NEXUM_SESSION_NOT_FOUND` 映射为带修复方向的稳定、可重试平台错误。
- 保留原 Session 绑定，不删除、不重建会话。

### Non-Goals

- 不改变 Session ID、数据库表结构、权限边界或 Chat Protocol URL。
- 不自动迁移、复制或删除 PostgreSQL 数据。
- 不把生产部署强制改成使用本地启动脚本。

## Decisions

### 1. 使用可选的平台数据库 URL进行启动期比对

Runtime 继续要求 `NEXUM_DATABASE_URL`。本地启动入口把 `SPRING_DATASOURCE_URL` 作为 `NEXUM_PLATFORM_DATABASE_URL` 传入，Runtime 只比较主机、端口和数据库名，不比较凭据，也不在错误中输出完整 URL。未提供平台 URL 时保持独立 Runtime 的现有启动能力；提供后发现错配则在监听端口前失败。

### 2. 不自动重建缺失 Session

桥接只识别 Runtime 返回体中的 `NEXUM_SESSION_NOT_FOUND`，返回 `DELIVERY_NEXUM_UNAVAILABLE` 和对齐数据库后重试的原因。自动重建可能产生空历史或重复执行，因此恢复仍由修正配置后重试完成。

### 3. 以仓库脚本作为本地启动契约

新增 `scripts/start-local-runtime.sh`，要求 `SPRING_DATASOURCE_URL` 和 `NEXUM_DATABASE_URL` 显式存在，并把平台 URL交给 Runtime。脚本不启动 Spring、不写数据库、不保存凭据；它只统一环境变量和 Runtime 启动命令。

## Risks / Trade-offs

- 旧的手工启动命令若没有设置 `NEXUM_PLATFORM_DATABASE_URL`，无法得到启动期错配检查；文档和脚本会把推荐路径固定下来。
- JDBC URL 与 PostgreSQL URL 格式不同，因此只比较无凭据的连接身份，而不要求字符串完全相同。
- Runtime 仍可能在平台 URL未注入的独立部署中指向错误数据库；该场景由部署系统负责注入一致配置，桥接诊断仍可暴露错配症状。

## Migration Plan

1. 先运行 Runtime 与 Spring 的现有测试，新增失败测试覆盖 URL错配和 404诊断。
2. 实现启动自检、桥接诊断和本地启动入口，更新 `.env.example` 与运行文档。
3. 通过 Runtime 类型检查、Bun测试和后端目标测试验证。
4. 在当前本地环境用 `nexum_craft_backend` 重启 Runtime，确认原 Session 可读，再进行浏览器回归。

## Open Questions

无。生产环境是否注入 `NEXUM_PLATFORM_DATABASE_URL` 属于部署配置选择，不阻塞本变更。
