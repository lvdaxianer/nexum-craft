# 认证 REST API

## 1. 模块概览

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 平台认证（`auth`） |
| 基础 URL | `<scheme>://<platform-host>/api/v1` |
| 账号来源 | 私有化部署由管理员预置或创建，不提供公开注册 |
| Access Token | 服务端可撤销的不透明 Bearer Token，默认有效期 15 分钟，仅返回 JSON 并由前端保存在内存 |
| Refresh Token | 服务端可撤销的不透明 Token；勾选记住我时默认有效期 7 天，未勾选时默认有效期 12 小时，仅通过 HttpOnly Cookie 传输 |
| Cookie 默认配置 | `NEXUM_REFRESH_TOKEN`、`HttpOnly`、`SameSite=Lax`、`Path=/api/v1/auth`；生产环境默认 `Secure` |
| 错误结构 | `{ errorCode, message, traceId, details }` |

刷新 Cookie 的名称、路径、Secure、SameSite 和有效期由服务端配置决定。未勾选记住我时 Cookie 是浏览器会话 Cookie，不设置 `Max-Age`，浏览器关闭后不会自动携带；服务端仍会在默认 12 小时后使刷新会话失效。勾选记住我时 Cookie 默认持久化 7 天。客户端不得把 Refresh Token 写入 LocalStorage、SessionStorage 或业务日志。跨域前后端部署时，HTTP 客户端必须携带 Cookie credentials。

除退出会话的 `204 No Content` 外，认证 JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)。本文接口示例展示的是 `data` 内层字段。

### 1.1 Controller 路由覆盖

| Controller | Method | 路由 | 文档章节 |
| --- | --- | --- | --- |
| `AuthController` | `GET` | `/api/v1/auth/captcha` | [获取验证码](#21-获取验证码) |
| `AuthController` | `GET` | `/api/v1/auth/password-key` | [获取密码加密公钥](#22-获取密码加密公钥) |
| `AuthController` | `POST` | `/api/v1/auth/login` | [登录](#23-登录) |
| `AuthController` | `POST` | `/api/v1/auth/refresh` | [刷新会话](#24-刷新会话) |
| `AuthController` | `GET` | `/api/v1/auth/me` | [读取当前身份](#25-读取当前身份) |
| `AuthController` | `POST` | `/api/v1/auth/logout` | [退出会话](#26-退出会话) |

所有接口均返回 `X-Trace-Id` 响应头。错误响应中的 `traceId` 用于排障，密码、Access Token、Refresh Token 和完整 Authorization 头不得写入日志。

密码接口采用应用层混合加密，即使开发环境使用 HTTP 也不会在 JSON 请求体中发送原始密码；生产部署仍建议同时启用 HTTPS。

## 2. 认证接口

### 2.1 获取验证码

#### 2.1.1 请求

```http
GET https://<platform-host>/api/v1/auth/captcha
```

不需要 Bearer Token，不需要请求体或请求 Cookie。

#### 2.1.2 成功响应

状态码：`200 OK`。

```json
{
  "captchaId": "fc41f52b45224f4a91c45836876ef4c7",
  "imageData": "data:image/svg+xml;base64,<SVG_BASE64>",
  "expiresAt": "2026-12-02T15:14:12Z"
}
```

| 字段 | 类型 | 必有 | 说明 |
| --- | --- | --- | --- |
| `captchaId` | string | 是 | 本次验证码标识，登录时原样提交 |
| `imageData` | string | 是 | 可直接设置到 `<img src>` 的 SVG data URL |
| `expiresAt` | string | 是 | ISO 8601 UTC 过期时间，默认 2 分钟 |

验证码答案只保存摘要，成功校验后立即消费；错误达到默认 5 次后立即消费。验证码错误、过期、已消费或标识不属于当前平台时统一返回 `400 CAPTCHA_INVALID`。

### 2.2 获取密码加密公钥

#### 2.2.1 请求

```http
GET <scheme>://<platform-host>/api/v1/auth/password-key
```

不需要 Bearer Token。响应中的公钥可缓存到 `keyId` 变化为止；私钥只由服务端环境变量或密钥管理系统注入。

#### 2.2.2 成功响应

```json
{
  "keyId": "2026-12",
  "algorithm": "RSA-OAEP-256",
  "publicKey": "<BASE64_SPKI_PUBLIC_KEY>"
}
```

`publicKey` 是 RSA SPKI DER 的标准 Base64 编码。客户端使用 RSA-OAEP/SHA-256 加密随机 AES-256-GCM 密钥，再用 AES-GCM 加密 `{password, issuedAt, nonce}`，登录和用户写接口的 `password` 字段必须使用以下对象：

```json
{
  "keyId": "2026-12",
  "encryptedKey": "<BASE64_RSA_CIPHERTEXT>",
  "iv": "<BASE64_12_BYTE_IV>",
  "ciphertext": "<BASE64_AES_GCM_CIPHERTEXT>"
}
```

明文字符串密码请求返回 `400 PASSWORD_ENCRYPTION_REQUIRED`；未知 key、密文格式错误、过期载荷和重复 nonce 分别返回 `400 PASSWORD_ENCRYPTION_INVALID`、`400 PASSWORD_ENCRYPTION_EXPIRED` 和 `409 PASSWORD_ENCRYPTION_REPLAYED`。

### 2.3 登录

#### 2.3.1 请求

```http
POST https://<platform-host>/api/v1/auth/login
Content-Type: application/json
```

不需要 Bearer Token。请求来源地址和用户名参与登录失败限流，默认 1 分钟最多 10 次尝试。

```json
{
  "username": "admin",
  "password": {
    "keyId": "2026-12",
    "encryptedKey": "<BASE64_RSA_CIPHERTEXT>",
    "iv": "<BASE64_12_BYTE_IV>",
    "ciphertext": "<BASE64_AES_GCM_CIPHERTEXT>"
  },
  "captchaId": "fc41f52b45224f4a91c45836876ef4c7",
  "captchaCode": "ABCD",
  "rememberMe": true
}
```

| 字段 | 类型 | 必有 | 说明 |
| --- | --- | --- | --- |
| `username` | string | 是 | 管理员预置或创建的用户名 |
| `password` | object | 是 | 应用层加密密码对象；不得记录到日志 |
| `captchaId` | string | 是 | [验证码](#21-获取验证码)返回的标识 |
| `captchaCode` | string | 是 | 用户输入的验证码文本，服务端按不区分大小写校验 |
| `rememberMe` | boolean | 否 | 是否在受信任设备上保持登录；默认 `false`，前端应显式提交 |

#### 2.3.2 成功响应

状态码：`200 OK`。

```http
Set-Cookie: NEXUM_REFRESH_TOKEN=<REFRESH_TOKEN>; Path=/api/v1/auth; Max-Age=604800; HttpOnly; SameSite=Lax
```

```json
{
  "accessToken": "<ACCESS_TOKEN>",
  "expiresAt": "2026-12-02T15:27:12Z",
  "user": {
    "id": 1,
    "username": "admin",
    "displayName": "平台管理员",
    "email": "admin@example.com",
    "departmentName": "平台管理部",
    "roleCodes": ["platform-admin"],
    "roleNames": ["平台管理员"],
    "permissionCodes": ["menu:dashboard", "menu:projects"]
  }
}
```

`accessToken` 用于后续请求的 `Authorization: Bearer <ACCESS_TOKEN>`。Refresh Token 不出现在 JSON 响应，只出现在 HttpOnly Cookie；响应不包含密码或密码摘要。

`rememberMe=true` 时返回带 `Max-Age=604800` 的持久化 Cookie；`rememberMe=false` 时返回不带 `Max-Age` 的浏览器会话 Cookie。两种策略都会在服务端保存可撤销会话，刷新时沿用登录时的策略。

#### 2.3.3 登录错误

| 状态码 | `errorCode` | 条件 |
| --- | --- | --- |
| `400` | `VALIDATION_ERROR` | 用户名、密码对象、验证码标识或验证码为空，或 JSON 格式错误 |
| `400` | `PASSWORD_ENCRYPTION_REQUIRED` | 密码未使用应用层加密对象提交 |
| `400` | `PASSWORD_ENCRYPTION_INVALID` | 加密对象或 keyId 无效 |
| `400` | `PASSWORD_ENCRYPTION_EXPIRED` | 加密载荷超出时间窗口 |
| `409` | `PASSWORD_ENCRYPTION_REPLAYED` | nonce 已被消费，不能重复提交 |
| `400` | `CAPTCHA_INVALID` | 验证码无效、过期、已消费或超出错误次数 |
| `401` | `AUTHENTICATION_FAILED` | 用户名不存在或密码错误，不泄露具体原因 |
| `403` | `ACCOUNT_DISABLED` | 用户已被管理员禁用 |
| `429` | `RATE_LIMITED` | 登录失败超过限流窗口 |

任何失败登录都不会创建 `user_sessions` 会话。

### 2.4 刷新会话

#### 2.4.1 请求

```http
POST https://<platform-host>/api/v1/auth/refresh
Cookie: NEXUM_REFRESH_TOKEN=<REFRESH_TOKEN>
```

不需要 Access Token。客户端必须携带 Cookie（浏览器 Fetch/Axios 使用 `credentials: "include"`）。Refresh Token 必须是当前会话最新一代且未过期。

#### 2.4.2 成功响应

状态码：`200 OK`。响应 JSON 结构与登录一致，同时通过 `Set-Cookie` 返回新 Refresh Token。服务端沿用该会话登录时的 `rememberMe` 策略：未勾选时不设置 `Max-Age`，勾选时默认设置 `Max-Age=604800`：

```json
{
  "accessToken": "<NEW_ACCESS_TOKEN>",
  "expiresAt": "2026-12-02T15:42:12Z",
  "user": {
    "id": 1,
    "username": "admin",
    "displayName": "平台管理员",
    "email": "admin@example.com",
    "departmentName": "平台管理部",
    "roleCodes": ["platform-admin"],
    "roleNames": ["平台管理员"],
    "permissionCodes": ["menu:dashboard", "menu:projects"]
  }
}
```

刷新是轮换操作：旧 Refresh Token 立即消费，不能再次使用。服务端对刷新记录加锁，重复使用旧 Token 会撤销整条会话；此后新旧 Access/Refresh Token 均返回 `401 SESSION_INVALID`。

### 2.5 读取当前身份

#### 2.5.1 请求

```http
GET https://<platform-host>/api/v1/auth/me
Authorization: Bearer <ACCESS_TOKEN>
```

#### 2.5.2 成功响应

状态码：`200 OK`，返回登录响应中的 `user` 结构。服务端会更新会话最近使用时间。

`email` 是用户管理邮箱，可能为空；`roleCodes` 是稳定角色编码；拥有 `platform-admin` 的内置超级管理员可访问所有已登记 API 策略和全部菜单。`permissionCodes` 仍返回角色继承的叶子权限编码，供前端展示和路由过滤使用；未知 API 路径仍按 fail-closed 规则拒绝。

#### 2.5.3 错误

| 状态码 | `errorCode` | 条件 |
| --- | --- | --- |
| `401` | `SESSION_INVALID` | Access Token 缺失、格式错误、过期、已轮换或已撤销 |
| `403` | `ACCOUNT_DISABLED` | 会话对应账号已被禁用 |

### 2.6 退出会话

#### 2.6.1 请求

```http
POST https://<platform-host>/api/v1/auth/logout
Authorization: Bearer <ACCESS_TOKEN>
Cookie: NEXUM_REFRESH_TOKEN=<REFRESH_TOKEN>
```

服务端按 Access Token 定位会话，撤销整条会话并消费当前 Refresh Token。

#### 2.6.2 成功响应

状态码：`204 No Content`，无响应体，并清理 Refresh Cookie：

```http
Set-Cookie: NEXUM_REFRESH_TOKEN=; Path=/api/v1/auth; Max-Age=0; HttpOnly; SameSite=Lax
```

退出后原 Access Token 和 Refresh Token 均不可继续使用。缺失、过期或已撤销的 Access Token 返回 `401 SESSION_INVALID`。

## 3. 通用错误响应

```json
{
  "errorCode": "SESSION_INVALID",
  "message": "会话无效",
  "traceId": "trace_auth_001",
  "details": {}
}
```

当前认证相关稳定错误码：

| `errorCode` | HTTP | 说明 |
| --- | ---: | --- |
| `VALIDATION_ERROR` | 400 | 请求字段或 JSON 不符合契约 |
| `CAPTCHA_INVALID` | 400 | 验证码无效 |
| `AUTHENTICATION_FAILED` | 401 | 用户名或密码错误 |
| `SESSION_INVALID` | 401 | 会话或凭证无效 |
| `ACCOUNT_DISABLED` | 403 | 账号不可用 |
| `RATE_LIMITED` | 429 | 请求超过限流边界 |
| `PASSWORD_ENCRYPTION_REQUIRED` | 400 | 密码必须使用应用层加密对象 |
| `PASSWORD_ENCRYPTION_INVALID` | 400 | 加密对象无效 |
| `PASSWORD_ENCRYPTION_EXPIRED` | 400 | 加密载荷已过期 |
| `PASSWORD_ENCRYPTION_REPLAYED` | 409 | 加密载荷 nonce 已重复使用 |
| `INTERNAL_ERROR` | 500 | 未预期服务端错误 |

## 4. 认证审计事件

认证接口会将安全生命周期写入平台审计表，供
[`GET /api/v1/audit/logs`](./audit.md#4-查询登录操作审计记录) 的 `LOGIN` 标签页查询。

| 动作 | 结果 | 触发时机 | 记录内容 |
| --- | --- | --- | --- |
| `LOGIN` / 登录 | `SUCCESS` | 登录成功 | 账号、客户端 IP、User-Agent、traceId |
| `LOGIN` / 登录 | `FAILED` | 密码、验证码、账号状态或登录限流失败 | 账号、稳定错误码；不保存密码 |
| `SESSION_REFRESHED` / 刷新登录会话 | `SUCCESS` 或 `FAILED` | Refresh Token 轮换或失败 | 客户端 IP、User-Agent、稳定错误码 |
| `LOGOUT` / 退出登录 | `SUCCESS` 或 `FAILED` | 会话退出或退出失败 | 已认证账号、会话元数据 |
| `SESSION_INVALID` / 会话失效 | `FAILED` | Bearer 会话过期、撤销或无效 | 客户端 IP、User-Agent、稳定错误码 |

审计写入使用独立事务；审计写入异常不会改变认证接口对调用方的稳定错误响应。验证码接口和审计查询接口不会生成新的认证审计事件。

## 5. cURL 示例

验证码需要由人工或前端读取图片后填写答案，以下示例使用占位值：

```bash
curl --request GET 'https://<platform-host>/api/v1/auth/captcha'

curl --request POST 'https://<platform-host>/api/v1/auth/login' \
  --cookie-jar cookies.txt \
  --header 'Content-Type: application/json' \
  --data '{"username":"admin","password":{"keyId":"<KEY_ID>","encryptedKey":"<BASE64_RSA_CIPHERTEXT>","iv":"<BASE64_12_BYTE_IV>","ciphertext":"<BASE64_AES_GCM_CIPHERTEXT>"},"captchaId":"<CAPTCHA_ID>","captchaCode":"<CAPTCHA_CODE>"}'

curl --request GET 'https://<platform-host>/api/v1/auth/me' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'

curl --request POST 'https://<platform-host>/api/v1/auth/refresh' \
  --cookie cookies.txt \
  --cookie-jar cookies.txt

curl --request POST 'https://<platform-host>/api/v1/auth/logout' \
  --cookie cookies.txt \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
```

## 6. 受保护 API 的菜单权限边界

除认证公开端点外，所有 `/api/v1/**` 请求都必须命中服务端集中策略。策略同时校验叶子菜单权限和接口操作权限；前端隐藏菜单只是展示层处理，不能替代服务端授权。未注册的 `/api/v1/**` 路由默认拒绝，直接调用返回 `403 FORBIDDEN`。

父菜单不生成权限编码。角色只保存叶子菜单权限；拥有任一子菜单才显示父分组，父分组的半选/全选状态由叶子权限计算。

| 接口范围 | 叶子菜单权限 | 额外操作权限 |
| --- | --- | --- |
| `/api/v1/dashboard/**` | `menu:dashboard` | 无 |
| `/api/v1/projects/**`、`/api/v1/deliveries/**` | `menu:projects` | 无 |
| `/api/v1/sessions/**`、`/api/v1/session-tags/**` | `menu:sessions` | 无 |
| `/api/v1/workspaces/**` | `menu:projects` | 无 |
| `/api/v1/organization/departments`、`/api/v1/admin/departments/**` | `menu:organization:departments` | `platform:user:manage` |
| `/api/v1/organization/users`、`/api/v1/admin/users/**` | `menu:organization:users` | `platform:user:manage` |
| `/api/v1/organization/roles/**`、`/api/v1/admin/roles/**`、`/api/v1/organization/permissions` | `menu:organization:roles` | `platform:user:manage` |
| `/api/v1/models/**` | `menu:marketplace:model` | `platform:user:manage` |
| `/api/v1/skills/**` | `menu:marketplace:skill` | 读：`platform:skill:read`/`platform:skill:manage`/`platform:user:manage`；写：`platform:skill:manage`/`platform:user:manage` |
| `/api/v1/prompts/**` | `menu:marketplace:prompt` | 读写规则同 Skill |
| `/api/v1/scenario-templates/**` | `menu:marketplace:scenario-template` | 读写规则同 Skill |
| `/api/v1/audit/logs/**` | `menu:audit:logs` | `platform:user:manage` |
| `/api/v1/audit/token-usage` | `menu:audit:token-usage` | 无 |
| `/api/v1/platform/settings`、`/api/v1/platform/root-status` | `menu:settings` | 设置写入需要 `platform:user:manage` |

`401` 表示未建立有效 Bearer 会话；`403` 表示会话有效但缺少菜单或操作权限。调用方不应通过重试绕过 `403`，应刷新当前用户权限摘要或联系平台管理员。
