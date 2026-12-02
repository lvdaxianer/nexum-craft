# Proposal

## Why

当前平台登录仍是单 Token 会话，前端使用 Mock Transport，无法支持生产环境所需的验证码、防暴力登录、短期访问凭证、长期刷新凭证和真实退出闭环。私有化平台需要把登录安全边界前置到服务端，并让前端在刷新页面和访问受保护接口时保持一致的会话状态。

## What Changes

- 增加一次性验证码获取与校验能力。
- 将登录凭证升级为短期 Access Token + 长期 Refresh Token。
- Refresh Token 使用 HttpOnly Cookie 保存，并在刷新时轮换。
- 登录、刷新、当前身份和退出接口形成完整服务端会话闭环。
- 增加统一密码复杂度校验，覆盖管理员初始化、管理员创建用户和后续密码变更入口。
- 前端从 Mock Transport 切换为真实 HTTP Transport，支持凭证注入、自动刷新和会话失效回登录页。
- 更新认证 REST API 文档与前后端契约测试。

## Capabilities

### New Capabilities

- `identity/auth-session`: 提供验证码、双 Token 会话创建、刷新轮换和退出撤销能力。

### Modified Capabilities

- `identity/user-auth`: 登录必须通过验证码，凭证改为双 Token，会话支持刷新轮换，密码必须符合统一复杂度策略。

## Impact

- 后端 Spring Security 认证过滤器、认证服务、认证 Controller、会话实体和数据库迁移。
- 后端新增验证码存储/过期实现和认证配置项。
- 前端 API Transport、认证 Store、登录页面、路由守卫和请求错误处理。
- `apis/auth.md` 与 `apis/frontend-transport.md`。
- 测试环境继续使用 H2；生产环境需要配置 Refresh Cookie 策略和验证码存储。
