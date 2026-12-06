# Design

## Context

See `proposal.md` for the motivation. 当前 Runtime 工厂把 SQLite persistence 直接绑定到启动流程，Spring Boot 只负责业务 PostgreSQL；Nexum beta4 已提供 PostgreSQL persistence、迁移和连接超时边界。前端 Session 与 Delivery adapter 使用平台 bridge，但将相对路径传给 Nexum client，而该版本的事件流实现会用 `new URL` 构造 SSE 地址。

## Goals / Non-Goals

**Goals:**

- 让 Runtime 通过显式的 PostgreSQL URL 启动并完成 Nexum schema migration。
- 保留 Runtime 自己的表边界，不写入 Spring 业务表。
- 让启动失败、数据库不可用和配置缺失都在监听业务端口前暴露。
- 让 Session、Delivery 两条前端 adapter 链路共享同一个绝对 URL 解析规则。
- 用测试验证连接配置、持久化恢复和 URL 构造。

**Non-Goals:**

- 本次不迁移或删除已有 SQLite 数据文件。
- 本次不改变 Spring Boot 的业务数据库、SessionBinding 表或认证协议。
- 本次不把 Runtime token、数据库凭据或模型 API Key 暴露给浏览器。
- 本次不修复 Nexum Agent 内部模型执行逻辑。

## Decisions

### 1. Runtime 使用 Nexum beta4 的 PostgreSQL persistence

在 Runtime 工厂中使用 `createPostgresPersistence({ databaseUrl, ... })`，由 Nexum 包负责表结构和 schema version migration。相比自行复制 Nexum 表结构，复用官方适配器可以避免 stores、event hub、idempotency 与 migration 漂移。SQLite 仅保留在测试辅助路径中，生产启动路径不再隐式回退。

### 2. 通过 `NEXUM_DATABASE_URL` 配置数据库

Runtime 读取 `NEXUM_DATABASE_URL`，并支持 `NEXUM_DB_MAX_CONNECTIONS`、`NEXUM_DB_CONNECT_TIMEOUT_MS`、`NEXUM_DB_QUERY_TIMEOUT_MS`、`NEXUM_DB_TRANSACTION_TIMEOUT_MS` 和 `NEXUM_DB_CLOSE_TIMEOUT_MS`。缺少 URL 时快速失败；日志只输出数据库类型和脱敏后的状态，不输出完整连接串。这样 Spring Boot、Runtime 和部署环境可以分别持有配置，不把业务数据库凭据硬编码到仓库。

### 3. 使用共享的前端 URL 解析函数

新增纯函数将 bridge path 解析为绝对 URL：绝对 URL 原样规范化，相对路径基于浏览器当前 `location.origin` 解析；在没有可用 origin 时抛出稳定的配置错误。Session 和 Delivery adapter 都通过该函数构造 baseUrl，确保 REST 与 SSE 使用同一地址。

### 4. 先验证失败，再实现最小修复

Runtime 先增加 PostgreSQL 配置和恢复测试；前端先增加相对 bridge path 的 URL 回归测试，再修改 adapter。完成后运行 Runtime typecheck/test、frontend typecheck/unit/build，并做一次真实本地 PostgreSQL 启动和 bridge URL 验证。

## Risks / Trade-offs

- **[Risk]** 现有 SQLite 中的测试会话不会自动出现在 PostgreSQL 中 → **Mitigation:** 保留文件不动，在文档中明确这是存储边界切换；需要迁移时另开数据迁移变更。
- **[Risk]** PostgreSQL schema migration 与业务 Flyway 分属两个所有者 → **Mitigation:** Runtime 只管理 `nexum_*` 表，Spring 只管理业务表，启动日志和测试验证两套 migration 不交叉。
- **[Risk]** 前端运行在非浏览器环境时没有 `location.origin` → **Mitigation:** URL 解析函数显式抛出配置错误，测试注入 origin，不回退成相对 URL。
- **[Risk]** Runtime 连接池配置过大导致本地 PostgreSQL 资源紧张 → **Mitigation:** 使用 beta4 的默认上限并允许环境变量覆盖，文档给出本地开发值。

## Migration Plan

1. 部署或本地启动 PostgreSQL，并创建 Runtime 使用的数据库账号和数据库。
2. 设置 `NEXUM_DATABASE_URL` 与 Runtime token、模型同步配置。
3. 启动 Runtime；连接检查和 Nexum migration 成功后再接受业务请求。
4. Spring Boot 继续通过 bridge 调用 Runtime，前端使用绝对 bridge URL。
5. 回滚时停止新 Runtime，恢复旧 SQLite 配置和旧 Runtime 版本；不删除 PostgreSQL 表或 SQLite 文件。

## Open Questions

无。SQLite 历史数据迁移不属于本次修复，另行设计。
