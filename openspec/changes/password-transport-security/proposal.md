# Proposal

## Why

当前登录、创建用户和修改密码接口把原始密码放在 JSON 请求体中。即使开发环境使用 HTTP，浏览器到服务端之间也不应直接暴露可复用的明文密码；同时，人员管理表单没有前置提示服务端的 12 位最小密码要求，导致用户只能看到笼统的“参数校验失败”。

## What Changes

- 新增服务端密码加密公钥接口，返回可轮换的 keyId 和 RSA 公钥。
- 前端使用 Web Crypto API 生成一次性 AES-GCM 会话密钥，并使用 RSA-OAEP/SHA-256 加密该密钥及密码载荷；登录、创建用户、修改密码均只传输加密密码对象。
- 服务端使用环境注入的 RSA 私钥解密，校验 keyId、时间窗口和一次性 nonce，随后沿用现有密码策略和不可逆密码摘要。
- 新增 nonce 消费记录，拒绝重复提交和过期加密载荷；日志、错误响应和审计详情不得输出原始密码、密文、私钥或令牌。
- 前端创建/编辑用户表单补齐 12–128 位密码校验、提交中的禁用状态和可恢复错误提示；后端为加密密码缺失、失效和重放提供稳定错误码。
- **BREAKING** 登录、创建用户、修改密码的请求密码字段从原始字符串变为加密密码对象；Mock transport 和接口文档同步更新。

## Capabilities

### New Capabilities

- `identity/password-transport-security`: 定义密码公钥发现、混合加密、时间窗口和 nonce 防重放行为。

### Modified Capabilities

- `identity/user-auth`: 登录和管理员创建用户必须使用加密密码载荷，服务端继续执行密码策略和摘要存储。
- `identity/auth-session`: 登录认证的密码输入改为加密载荷，失败仍不得创建会话。
- `organization/user-lifecycle`: 用户编辑密码改为加密载荷，并继续保持内置管理员与用户生命周期约束。
- `platform/frontend-auth-integration`: 浏览器真实登录前先取得公钥并在请求前完成加密，Mock 模式保持可重复。

## Impact

- 后端认证 Controller、登录服务、组织用户写服务、认证配置、Flyway PostgreSQL/H2 迁移和 API 错误契约。
- 前端认证/组织 API、Web Crypto 公共模块、登录页、人员抽屉和 Mock handlers。
- `NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY`、`NEXUM_AUTH_PASSWORD_ENCRYPTION_KEY_ID` 等部署配置；私钥只由环境或密钥管理系统注入，不提交仓库。
- `apis/auth.md`、`apis/organization.md` 及 `.env.example`。
