# 认证 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 平台认证（`auth`） |
| 文档路径 | `apis/auth.md` |
| 模块职责 | 私有化平台管理员预置用户登录、读取当前身份和撤销会话 |
| 基础 URL / 版本 | `https://<platform-host>/api/v1` |
| 通用认证与约定 | 登录成功返回服务端可撤销 Bearer 会话；除登录、当前身份和退出接口外，`/api/v1/**` 需要 Bearer 认证。错误响应包含 `errorCode`、`message`、`traceId` 和 `details`。请求 Cookie 不适用。 |

### 1.1 对外 Controller/route 覆盖表

| Controller / 路由归属 | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `AuthController` | `POST /api/v1/auth/login` | [登录](#21-登录) | 已覆盖 |
| `AuthController` | `GET /api/v1/auth/me` | [读取当前身份](#22-读取当前身份) | 已覆盖 |
| `AuthController` | `POST /api/v1/auth/logout` | [退出会话](#23-退出会话) | 已覆盖 |

## 2. 登录

### 2.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 管理员用户登录 |
| 接口用途 | 校验平台管理员添加的用户名和密码，创建可撤销的服务端会话 |
| 业务场景 | 私有化平台用户进入平台时调用；用户必须已由管理员预置且处于启用状态 |
| 权限要求 | 不需要 Bearer；平台标识由服务端部署配置确定 |
| 幂等性 | 非幂等；每次成功请求创建一个新的会话 |
| 版本 | `/api/v1` |

### 2.2 请求定义

#### 2.2.1 Method and URL

```http
POST https://<platform-host>/api/v1/auth/login
```

| 项目 | 内容 |
| --- | --- |
| Method | `POST` |
| URL | `/api/v1/auth/login` |
| Content-Type | `application/json` |
| Accept | `application/json` |

#### 2.2.2 param

路径参数：不适用。

查询参数：不适用。

表单参数：不适用。

#### 2.2.3 Request headers

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Content-Type` | 是 | MIME type | `application/json` | 请求体编码 | 按服务端校验返回错误 |
| `Accept` | 否 | MIME type | `application/json` | 响应媒体类型 | 按客户端默认协商 |
| `X-Trace-Id` | 否 | 受限字符串 | `trace_login_001` | 请求链路关联 | 非法时服务端生成新的 traceId |

#### 2.2.4 Request cookies

请求 Cookie：不适用。

#### 2.2.5 requestBody

请求体为必填 JSON 对象，未知字段当前由 JSON 映射配置决定，待确认是否在后续统一禁止。

```json
{
  "username": "admin",
  "password": "<PASSWORD>"
}
```

| 字段路径 | 类型 | 必填 | 默认值 | 格式/范围/枚举 | 示例 | 业务说明 |
| --- | --- | --- | --- | --- | --- | --- |
| `username` | string | 是 | 无 | 非空 | `admin` | 管理员登录名 |
| `password` | string | 是 | 无 | 非空；不得在日志中记录 | `<PASSWORD>` | 登录密码 |

#### 2.2.6 限流规则

服务端按“请求来源地址 + 用户名”维护进程内有界失败窗口。默认窗口为 1 分钟、最多 10 次失败尝试；部署可通过 `NEXUM_AUTH_LOGIN_WINDOW` 和 `NEXUM_AUTH_LOGIN_MAX_ATTEMPTS` 调整。超过限制返回 `429 RATE_LIMITED`。成功登录会清除该组合键的失败计数。当前限流状态不跨实例共享，分布式部署的统一限流方案待后续确认。

### 2.3 响应定义

#### 2.3.1 Response overview

| HTTP 状态码 | 业务含义 | 触发条件 | 调用方处理 |
| --- | --- | --- | --- |
| `200 OK` | 登录成功 | 凭据正确且账号启用 | 保存 `accessToken`，后续请求使用 Bearer |
| `400 Bad Request` | 参数错误 | 用户名或密码为空、JSON 格式错误等 | 修正请求后重试 |
| `401 Unauthorized` | 认证失败 | 用户名不存在或密码错误 | 不要向用户透露具体失败原因 |
| `403 Forbidden` | 账号不可用 | 用户已被禁用 | 联系平台管理员 |
| `429 Too Many Requests` | 登录限流 | 失败次数超过窗口上限 | 等待窗口结束后重试 |
| `500 Internal Server Error` | 服务端错误 | 未预期内部异常 | 携带 `traceId` 联系管理员 |

#### 2.3.2 Response headers

| Header | 出现条件 | 示例 | 用途 |
| --- | --- | --- | --- |
| `Content-Type` | `200` 或错误响应有正文时 | `application/json` | 响应媒体类型 |
| `X-Trace-Id` | 所有请求 | `trace_login_001` | 排障关联 |
| `Retry-After` | `429` | 待确认 | 当前实现未返回，待后续补充 |

#### 2.3.3 Response cookies

响应 Cookie：不适用。会话令牌通过 JSON 返回，不写入 Cookie。

#### 2.3.4 Success response

```json
{
  "accessToken": "<ACCESS_TOKEN>",
  "expiresAt": "2026-12-02T20:00:00Z",
  "user": {
    "id": 1,
    "username": "admin",
    "displayName": "平台管理员",
    "departmentName": "平台管理部",
    "roleNames": ["平台管理员"]
  }
}
```

| 字段路径 | 类型 | 必有/可选 | nullable | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `accessToken` | string | 必有 | 否 | `<ACCESS_TOKEN>` | 后续请求使用的 Bearer 令牌；仅返回给调用方 |
| `expiresAt` | string | 必有 | 否 | `2026-12-02T20:00:00Z` | ISO 8601 UTC 过期时间 |
| `user.id` | integer | 必有 | 否 | `1` | 用户主键 |
| `user.username` | string | 必有 | 否 | `admin` | 用户名 |
| `user.displayName` | string | 必有 | 否 | `平台管理员` | 展示名称 |
| `user.departmentName` | string | 必有 | 否 | `平台管理部` | 部门名称；无部门时为空字符串 |
| `user.roleNames` | array<string> | 必有 | 否 | `["平台管理员"]` | 角色名称列表 |

### 2.4 读取当前身份

#### 2.4.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 读取当前登录用户 |
| 接口用途 | 校验当前会话并返回用户展示信息 |
| 业务场景 | 页面启动、刷新或需要展示当前用户信息时调用 |
| 权限要求 | `Authorization: Bearer <ACCESS_TOKEN>` |
| 幂等性 | 幂等只读请求；服务端会刷新会话最后活跃时间 |
| 版本 | `/api/v1` |

#### 2.4.2 请求定义

```http
GET https://<platform-host>/api/v1/auth/me
```

路径参数、查询参数、请求体和请求 Cookie：不适用。

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <ACCESS_TOKEN>` | `Bearer <ACCESS_TOKEN>` | 当前会话认证 | 返回 `401 SESSION_INVALID` |
| `X-Trace-Id` | 否 | 受限字符串 | `trace_me_001` | 请求链路关联 | 非法时服务端生成新的 traceId |

成功响应为 `200 OK`，响应体为 `UserSummary`，结构与登录响应中的 `user` 字段一致。响应 Cookie 不适用。

#### 2.4.3 错误响应

除通用 `400`、`500` 外，当前接口返回 `401 SESSION_INVALID`（令牌缺失、过期、撤销或格式非法）或 `403 ACCOUNT_DISABLED`（账号已被禁用）。错误体示例：

```json
{
  "errorCode": "SESSION_INVALID",
  "message": "会话无效",
  "traceId": "trace_me_002",
  "details": {}
}
```

### 2.5 退出会话

#### 2.5.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 撤销当前登录会话 |
| 接口用途 | 立即撤销当前 Bearer 会话 |
| 业务场景 | 用户主动退出或平台前端清理本地会话时调用 |
| 权限要求 | `Authorization: Bearer <ACCESS_TOKEN>` |
| 幂等性 | 对当前有效会话执行一次撤销；重复使用同一令牌返回 `401 SESSION_INVALID` |
| 版本 | `/api/v1` |

#### 2.5.2 请求定义

```http
POST https://<platform-host>/api/v1/auth/logout
```

路径参数、查询参数、请求体和请求 Cookie：不适用。

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <ACCESS_TOKEN>` | `Bearer <ACCESS_TOKEN>` | 指定待撤销会话 | 返回 `401 SESSION_INVALID` |
| `X-Trace-Id` | 否 | 受限字符串 | `trace_logout_001` | 请求链路关联 | 非法时服务端生成新的 traceId |

#### 2.5.3 响应定义

成功返回 `204 No Content`，无响应体、无响应 Cookie。会话撤销后，原令牌不能继续访问当前身份或其他受保护 API。

### 2.6 Complete examples

#### 2.6.1 登录 curl

```bash
curl --request POST 'https://<platform-host>/api/v1/auth/login' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --header 'X-Trace-Id: trace_login_001' \
  --data '{"username":"admin","password":"<PASSWORD>"}'
```

#### 2.6.2 Bearer 请求 curl

```bash
curl --request GET 'https://<platform-host>/api/v1/auth/me' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

#### 2.6.3 错误响应通用结构

```json
{
  "errorCode": "RATE_LIMITED",
  "message": "请求过于频繁",
  "traceId": "trace_login_003",
  "details": {}
}
```

调用方应根据 `errorCode` 处理分支，并在反馈问题时携带 `traceId`；不要把 `accessToken`、密码或完整 Authorization 头写入日志。
