# Proposal

## Why

当前 MCP 广场只有前端演示数据和授权假动作，上传、审核、持久化和 Agent 工具发现没有形成真实闭环。平台需要让管理员上传已部署 MCP 的 JSON/YAML 配置，审核通过后将其作为平台级全局工具服务接入所有 Agent，同时保留可撤回、可审计和可恢复的运行边界。

## What Changes

- 新增平台级 MCP 资源与不可变版本，支持 JSON/YAML 配置上传、严格校验、分页查询和安全摘要展示。
- 新增待审核、已审核、启停、删除和审核意见生命周期；审核通过即自动进入全局有效 MCP 集合，无项目/工作区授权步骤。
- 新增 Runtime 专用 active-config 接口和 Nexum Runtime MCP Registry，同步所有当前平台有效 MCP 并把发现到的工具提供给 Agent。
- 为外部 MCP 连接增加超时、有限重试、单服务隔离、last-known-good 降级、版本 revision 和安全配置引用。
- 将 MCP 广场从 Mock 授权页面改为真实上传/审核/全局状态页面，补齐加载、错误、重试、空态和权限反馈。
- 新增 MCP API 文档、审计事件、数据库迁移、后端/Runtime/前端测试和集成验证。

## Capabilities

### New Capabilities

- `platform/mcp-marketplace`: 平台 MCP 配置的上传、版本、审核、启停、删除、分页和审计生命周期。
- `platform/mcp-global-runtime`: 审核通过的 MCP 配置如何被 Runtime 同步、连接、发现工具并作为全局 Agent 工具使用。

### Modified Capabilities

- None.

## Impact

- Spring Boot：新增 MCP domain/repository/service/controller、Flyway migration、权限/审计映射和 Runtime 内部配置接口。
- Nexum Runtime：新增平台 MCP 配置同步、受控连接管理和工具注册适配层；现有会话工具目录会增加全局 MCP 工具来源。
- Vue 前端：改造 `McpMarketplacePage`、marketplace API/store、上传/审核交互、Mock handler 和 i18n。
- API 文档：新增 `apis/mcp-management.md`，覆盖浏览器管理接口和 Runtime active-config 契约。
- 运行配置：复用现有平台 Runtime 地址与认证边界；MCP 配置中的敏感值只允许环境变量引用，不提交真实凭据。
