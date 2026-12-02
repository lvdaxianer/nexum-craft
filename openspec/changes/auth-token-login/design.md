# Design

## Context

当前后端使用 Spring Boot + Spring Security + JPA + Flyway，认证凭证是单个服务端可撤销 Bearer Token，`user_sessions` 已能保存 Token 摘要和会话过期时间。前端 Vue 3 使用统一 `ApiClient`，默认接入 Mock Transport；生产真实接口尚未接通。详见 proposal.md 和本变更的规格文件。

## Goals / Non-Goals

**Goals:**

- 在现有认证模型上实现验证码、Access Token、Refresh Token、轮换和退出撤销。
- 保持单公司私有化部署模型，平台标识仍由服务端配置决定。
- 让前端真实 HTTP 请求具备凭证注入、刷新恢复、401 重试一次和退出清理能力。
- 让管理员初始化和创建用户使用同一套密码策略。
- 保持 API 错误、traceId、审计和现有权限模型不变。

**Non-Goals:**

- 本变更不实现短信、邮件或第三方身份源登录。
- 本变更不实现多因素认证、找回密码和多端会话管理页面。
- 本变更不引入 JWT；后续如有规模需求可单独评估无状态访问凭证。
- 本变更不将业务模块全部切换为真实后端接口，只打通认证所需的 Transport 基础。

## Decisions

### 1. 使用两个不透明的服务端凭证

Access Token 默认 15 分钟，Refresh Token 默认 7 天；两个凭证均使用高熵随机值，数据库只保存 SHA-256 摘要。沿用服务端会话可以在退出、禁用用户和刷新重放时立即撤销，避免 JWT 黑名单和权限变更延迟。JWT 是备选方案，但会增加撤销列表和密钥轮换复杂度，本阶段不采用。

### 2. Refresh Token 使用 HttpOnly Cookie

登录和刷新响应使用 `HttpOnly`、生产环境 `Secure`、`SameSite=Lax` 的 Cookie 保存 Refresh Token，Cookie Path 限定为 `/api/v1/auth`。Access Token 仅保存在前端内存并通过 Authorization Header 发送，降低长期凭证被 XSS 读取的风险。真实前后端分离部署时由 HTTP Transport 使用 `credentials: include`，服务端配置允许的前端 Origin。

### 3. 验证码使用数据库短期记录

验证码记录保存 `captcha_id`、答案摘要、过期时间、失败次数和消费时间，答案不落明文；默认 2 分钟过期，最多 5 次错误，成功或超限立即消费。数据库方案不新增 Redis 运行依赖，并能在多实例部署时共享状态；验证码请求量较低，数据库开销可接受。

### 4. 使用会话行支持 Refresh Token 轮换

扩展现有 `user_sessions`：分别保存 Access/Refresh 摘要、各自过期时间、Refresh 轮换版本和撤销原因，并保留最后活跃时间、客户端 IP 和 User-Agent。另用平台隔离的刷新凭证历史表保存每代 Refresh 摘要及消费时间；刷新事务内锁定当前记录、替换会话摘要和版本，旧凭证再次出现时撤销整条会话，防止重放。

### 5. 前端 ApiClient 统一处理认证

扩展 `ApiRequest` 支持请求 Header 和跳过刷新标志。`ApiClient` 负责注入内存 Access Token；受保护请求收到 401 时通过单飞 Refresh 请求获取新 Access Token，然后只重试原请求一次。登录、验证码、刷新和登出接口不参与自动刷新，防止递归请求。认证 Store 负责用户状态、初始化恢复和退出清理。

### 6. 统一后端密码策略

密码长度为 12–128 位，至少满足大写、小写、数字、特殊字符四类中的三类，不得包含用户名，不得包含空白字符，并拒绝配置的常见弱密码集合。策略用于初始化管理员和用户创建/修改，不用于登录时重复拦截历史密码。当前阶段先抽取可复用策略服务，修改密码接口留在后续变更，但创建用户和初始化管理员必须复用该策略。

## Risks / Trade-offs

- [Risk] 数据库保存验证码会产生短期垃圾记录 → 通过过期查询清理和验证码接口限流控制，后续可替换为 Redis 实现而不改变接口。
- [Risk] Access Token 仅保存在内存，浏览器整页重载会短暂丢失登录态 → 应用启动自动调用 Refresh 接口恢复，失败后才进入登录页。
- [Risk] Refresh Cookie 在跨域部署时受浏览器策略影响 → 通过同站部署优先、明确 CORS/credentials 配置和生产 Secure 配置验证。
- [Risk] 旧单 Token 数据库记录无法直接映射新字段 → Flyway 迁移保留旧字段兼容窗口，部署时清理旧会话；旧客户端需要重新登录。
- [Risk] 前端自动刷新可能导致并发请求风暴 → 使用共享刷新 Promise，所有并发 401 请求等待同一次刷新结果。

## Migration Plan

1. 执行数据库迁移，新增验证码表并扩展会话字段；旧活动会话标记为撤销，要求用户重新登录。
2. 部署后端并配置 Access/Refresh TTL、Cookie Secure/SameSite、验证码策略和密码弱口令配置。
3. 部署前端真实 HTTP Transport，并验证登录、刷新、退出和 401 恢复。
4. 回滚时回退前端到 Mock/旧客户端并保留新增数据库字段；不恢复旧活动 Token，避免凭证语义混用。

## Open Questions

无。验证码形式本阶段采用服务端返回图片内容，后续可以在不改变登录请求结构的情况下替换为滑块或外部验证码服务。
