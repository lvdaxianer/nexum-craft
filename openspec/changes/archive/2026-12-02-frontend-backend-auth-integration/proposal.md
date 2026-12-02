# Proposal

## Why

认证代码已经具备真实 HTTP transport，但本地开发默认仍可能落到 Mock，且 Vite 没有把 `/api` 请求转发到 Spring Boot。需要补齐联调入口并用真实浏览器流程验证登录、会话恢复和退出登录，确保前后端真正连通。

## What Changes

- 开发模式默认使用真实 HTTP transport，测试模式保持 Mock transport。
- 增加可配置的 Vite API 代理目标和环境变量模板说明。
- 通过真实 Spring Boot 测试 profile 验证验证码、登录、Refresh 恢复和退出登录。
- 保留 Access Token 内存策略与 HttpOnly Refresh Cookie，不增加前端敏感凭证持久化。

## Capabilities

### New Capabilities

- `platform/frontend-auth-integration`: 定义前端开发环境连接真实认证 API 的边界和可验证行为。

### Modified Capabilities

- 无。

## Impact

- 前端 Vite 开发代理、API transport 默认模式和环境变量模板。
- 前端认证 API/Store 的真实浏览器联调验证。
- Spring Boot 测试 profile、H2 数据库和本地启动命令。
- 不新增运行时依赖，不改变后端认证接口契约。
