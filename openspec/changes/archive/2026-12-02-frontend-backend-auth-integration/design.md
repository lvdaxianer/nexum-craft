# Design

## Context

前端业务 API 已经使用相对 `/api/v1` 路径，`HttpApiTransport` 已支持 Cookie credentials 和内存 Access Token。当前缺口是开发服务器没有代理配置，且 transport 的默认选择在开发环境不够明确。

## Goals / Non-Goals

**Goals:**

- 让 `npm run dev` 在本地默认能够连接 `http://localhost:8080` 的 Spring Boot。
- 让测试环境继续使用 Mock，不依赖数据库或正在运行的后端。
- 用真实 HTTP 浏览器流程验证认证闭环。

**Non-Goals:**

- 不改变后端认证接口、Cookie 策略或数据库结构。
- 不把 Refresh Token 暴露给 JavaScript 或持久化到浏览器存储。
- 不在本任务实现生产反向代理、TLS 证书或数据库部署。

## Decisions

### 1. Vite 代理承担本地跨源隔离

开发服务器将 `/api` 代理到 `VITE_DEV_API_ORIGIN`，默认 `http://localhost:8080`。这样浏览器保持同源请求，Refresh Cookie 不需要额外的开发 CORS 配置；生产环境由部署层提供同源反向代理或显式 CORS。

### 2. 开发与测试按运行模式选择 transport

`VITE_API_MODE` 显式配置优先；未配置时，Vite development 使用 HTTP，Vitest 使用 Mock。这样真实开发联调默认不被 Mock 掩盖，同时单元测试保持确定性。

### 3. 真实联调使用测试 profile

后端使用 `test` profile 的 H2 和 Flyway，运行时通过环境变量提供演示管理员账号密码。联调验证只验证认证边界，不依赖外部 PostgreSQL。

## Risks / Trade-offs

- [开发环境没有启动后端] → 页面会显示网络错误；启动说明和健康检查命令必须写入文档。
- [测试 profile 的管理员凭据不一致] → 用同一组临时环境变量启动后端和浏览器测试，并避免提交凭据。
- [生产部署仍是跨域] → 生产部署必须配置同源反向代理或正确的 CORS/credentials 策略，本地代理不替代生产安全配置。
