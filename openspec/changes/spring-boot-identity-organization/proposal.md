# Proposal

## Why

Nexum Craft 已完成 Vue 前端原型，但还没有承载私有化平台身份、组织和权限边界的 Spring Boot 业务后端。现在建立第一组真实接口，可以让“一个公司一个平台、管理员添加用户、多级组织和角色权限”从 Mock 契约进入可持久化、可审计的服务边界，同时为后续项目、工作区和 Nexum Bridge 接入提供统一认证上下文。

## What Changes

- 新增 Spring Boot 业务后端工程，使用 Java 21、Maven、PostgreSQL 和 Flyway。
- 新增无注册入口的登录、当前用户和退出能力；用户只能由管理员创建。
- 新增多级部门、用户、角色和权限查询接口，以及管理员用户管理基础动作。
- 建立统一的参数校验、认证、授权、错误码和 traceId 响应契约。
- 建立开发、测试、生产配置隔离，禁止将密钥和生产连接信息提交到仓库。
- 为对外接口提供按业务模块组织的 REST 文档和覆盖成功、校验、未认证、越权、冲突与恢复路径的测试。

## Capabilities

### New Capabilities

- `identity/user-auth`: 私有化平台登录、当前用户会话和管理员创建用户的认证能力。
- `organization/access-control`: 多级组织、人员、角色和权限查询与授权边界。
- `platform-api-contract`: 统一 API 响应、错误码、参数校验和请求追踪契约。

### Modified Capabilities

- 无。

## Impact

- 新增 `backend/` Spring Boot Maven 模块及 PostgreSQL/Flyway 配置。
- 新增 `/api/v1/auth/*`、`/api/v1/organization/*` 对外 REST 路由。
- 前端后续将把现有 Auth/Organization API 适配到真实后端；本变更保持现有 Mock 字段语义兼容。
- 暂不接入项目、工作区文件操作、Skill/MCP/模型市场和 Nexum Agent Runtime；这些能力复用本阶段的认证与组织上下文。
