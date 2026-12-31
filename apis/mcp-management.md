# MCP 全局管理 API

MCP 配置由平台管理员上传并审核。配置通过审核后自动成为当前平台所有 Agent 的全局 MCP 工具集，不需要项目或工作区再次授权。配置未通过审核、被停用或被删除时，Runtime 的下一次同步会将其移出工具集。

除 `204 No Content` 外，JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)。所有接口都按平台范围查询，服务端不会接受请求体中的 `platformId`、`enabled` 或生命周期字段。

## 1. 上传配置

`POST /api/v1/mcps`

需要 `menu:marketplace:mcp` 和 `platform:mcp:manage` 权限。请求使用 `multipart/form-data`，字段名为 `file`，支持 `.json`、`.yaml` 和 `.yml`，大小上限 256 KiB。

配置只允许以下字段：

```json
{
  "name": "weather",
  "description": "weather tools",
  "transport": "http",
  "url": "https://mcp.example.com/sse",
  "headers": {"Authorization": "${MCP_TOKEN}"}
}
```

`transport` 为 `http` 时只允许 `http`/`https` 地址，拒绝用户信息、回环/链路本地/私有 IP、`localhost`、`.local` 和 `.internal` 主机；敏感 Header 必须是 `${ENV_NAME}` 引用。`transport` 为 `stdio` 时使用 `command`、`args`、`cwd` 和 `env`，命令不得包含 Shell 拼接符、空格或路径穿越片段，敏感环境变量只能引用 `${ENV_NAME}`。

成功返回 `201`，资源状态为 `PENDING`、`enabled=false`。同名配置会生成递增版本，并使新版本重新进入待审核状态；如果同名资源之前被逻辑删除，重新上传会恢复该逻辑资源后再创建待审核版本，逻辑删除记录不占用活动名称唯一名额。服务端保存脱敏配置引用和 SHA-256 摘要，不保存访问令牌明文。

## 2. 查询、审核和停用

- `GET /api/v1/mcps?status=PENDING&keyword=weather&page=1&pageSize=20`：按平台分页查询安全摘要，`pageSize` 最大 100。
- `POST /api/v1/mcps/{id}/review`：审核当前版本。
- `POST /api/v1/mcps/{id}/enabled`：停用或重新启用已审核资源。
- `DELETE /api/v1/mcps/{id}?resourceLockVersion=1`：删除已停用资源。

审核请求示例：

```json
{
  "decision": "APPROVE",
  "resourceLockVersion": 0
}
```

驳回时使用 `decision=REJECT` 并提供 `comment`。通过审核会在同一事务内将资源置为 `APPROVED`、`enabled=true` 并推进平台 revision；资源随即进入全局 active-config。停用会置为 `DISABLED` 并推进 revision。所有变更要求客户端携带当前 `resourceLockVersion`，过期版本返回 `MCP_VERSION_CONFLICT`。

## 3. Runtime 全局配置

### 3.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | Runtime 读取平台级 MCP active-config |
| 接口用途 | 向 Nexum Runtime 返回当前平台审核通过且启用的全局 MCP 工具集 |
| 调用方 | Backend 与同一平台范围内的 Nexum Runtime；禁止浏览器、普通 Agent 或第三方直接调用 |
| 前置条件 | Backend 与 Runtime 配置相同的服务令牌和平台标识；配置至少完成数据库迁移 |
| 权限要求 | 内部服务令牌必须有效，`X-Nexum-Platform-Id` 必须等于 Backend 的 `NEXUM_PLATFORM_ID` |
| 幂等性 | `GET` 只读且幂等；Runtime 应按返回的 `revision` 同步 |
| 版本 | 内部路由，不属于 `/api/v1` 用户 API 版本 |

该接口使用 `/api/internal/nexum/**` 内部边界，不走浏览器用户 Access Token 的会话过滤器。浏览器页面只调用本文件第 1、2 节的 `/api/v1/mcps` 管理接口；不能把普通用户会话令牌当作 Runtime 服务令牌。

### 3.2 请求定义

#### 3.2.1 Method and URL

```http
GET http://127.0.0.1:8080/api/internal/nexum/mcps/active
```

生产环境将 `http://127.0.0.1:8080` 替换为 Backend 的内部地址。该地址来自 `NEXUM_PLATFORM_API_URL` 或部署编排配置，具体域名待部署环境确认。

| 项目 | 内容 |
| --- | --- |
| Method | `GET` |
| URL | `http://127.0.0.1:8080/api/internal/nexum/mcps/active` |
| Content-Type | 不适用，无请求体 |
| Accept | `application/json` |

#### 3.2.2 param

##### Path parameters

不适用。

##### Query parameters

不适用。

##### Form or other parameters

不适用。

#### 3.2.3 Request headers

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <NEXUM_BRIDGE_TOKEN>` | `Bearer <RUNTIME_SERVICE_TOKEN>` | Backend 与 Runtime 之间的服务认证 | 返回 `401 UNAUTHORIZED` |
| `X-Nexum-Platform-Id` | 是 | 非空字符串 | `company-demo` | 声明 Runtime 请求的平台范围 | 缺失/空值返回 `403 FORBIDDEN`；与 Backend 配置不一致返回 `403 FORBIDDEN` |
| `Accept` | 否 | MIME type | `application/json` | 声明响应格式 | 按服务端默认响应处理 |

服务令牌由部署环境通过 `NEXUM_BRIDGE_TOKEN` 注入，文档、日志和请求示例不得填写真实值。

#### 3.2.4 Request cookies

请求 Cookie：不适用。该内部接口不读取浏览器刷新 Cookie 或用户会话 Cookie。

#### 3.2.5 requestBody

请求体：不适用。平台范围只能通过 `X-Nexum-Platform-Id` 请求头声明，服务端不会接受请求体中的 `platformId`、审核状态或启停状态。

### 3.3 响应定义

#### 3.3.1 Response overview

| HTTP 状态码 | 业务含义 | 触发条件 | 调用方处理 |
| --- | --- | --- | --- |
| `200 OK` | 读取成功 | 服务令牌和平台范围校验通过 | 按 `revision` 应用 `data.servers` |
| `401 Unauthorized` | 内部服务未认证 | `Authorization` 缺失、格式错误、令牌错误，或 Backend 未配置服务令牌 | 不要清理浏览器用户会话；修复服务配置后重试 |
| `403 Forbidden` | 平台范围不允许 | `X-Nexum-Platform-Id` 缺失、为空或与 Backend 平台不一致 | 停止本次同步，修复平台范围配置后重试 |

#### 3.3.2 Response headers

| Header | 出现条件 | 示例 | 用途 |
| --- | --- | --- | --- |
| `Content-Type` | `200` 或 JSON 错误响应 | `application/json` | 响应媒体类型 |

响应 Cookie：不适用。

#### 3.3.3 Success response

HTTP 状态为 `200 OK`，统一成功 envelope 为 `code/message/data`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "platformId": "company-demo",
    "revision": 3,
    "servers": [
      {
        "id": "018f2a6e-6a26-7b6e-8c50-5b1b3e65c9f0",
        "name": "weather",
        "version": 1,
        "transport": "HTTP",
        "url": "https://mcp.example.com/sse",
        "headers": {"Authorization": "${MCP_TOKEN}"},
        "command": "",
        "args": [],
        "cwd": "",
        "env": {}
      }
    ]
  }
}
```

| 字段路径 | 类型 | 必有/可选 | nullable | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `code` | string | 必有 | 否 | `OK` | 固定成功码 |
| `message` | string | 必有 | 否 | `操作成功` | 安全提示 |
| `data.platformId` | string | 必有 | 否 | `company-demo` | 已通过鉴权的平台范围 |
| `data.revision` | integer | 必有 | 否 | `3` | 平台 MCP 配置修订号 |
| `data.servers` | array<object> | 必有 | 否 | `[...]` | 当前有效 MCP 集合；无配置时为空数组 |
| `data.servers[].id` | UUID | 必有 | 否 | `018f...c9f0` | MCP 资源标识 |
| `data.servers[].name` | string | 必有 | 否 | `weather` | MCP 名称 |
| `data.servers[].version` | integer | 必有 | 否 | `1` | 当前版本号 |
| `data.servers[].transport` | enum | 必有 | 否 | `HTTP` / `STDIO` | MCP 传输类型 |
| `data.servers[].url` | string | 必有 | 是 | `https://...` | HTTP MCP 地址；STDIO 时为空 |
| `data.servers[].headers` | object<string,string> | 必有 | 否 | `{}` | HTTP 请求头引用，不含明文凭据 |
| `data.servers[].command` | string | 必有 | 否 | `npx` | STDIO 命令；HTTP 时为空字符串 |
| `data.servers[].args` | array<string> | 必有 | 否 | `[]` | STDIO 参数 |
| `data.servers[].cwd` | string | 必有 | 否 | `""` | STDIO 工作目录 |
| `data.servers[].env` | object<string,string> | 必有 | 否 | `{}` | STDIO 环境变量引用 |

响应只包含 `reviewStatus=APPROVED`、`enabled=true`、`deleted=false` 且为当前版本的 MCP；不包含审核意见、明文凭据或项目/工作区授权信息。Runtime 应以最后一次成功配置作为 last-known-good；单个 MCP 连接失败不得阻断其他 MCP 或 Agent 会话。

#### 3.3.4 Error response

错误响应由统一异常处理器返回，不包含请求令牌或内部堆栈：

```json
{
  "errorCode": "UNAUTHORIZED",
  "message": "未认证",
  "traceId": "trace_example_002",
  "details": {}
}
```

| 字段路径 | 类型 | 必有/可选 | 示例 | 说明 |
| --- | --- | --- | --- | --- |
| `errorCode` | string | 必有 | `UNAUTHORIZED` / `FORBIDDEN` | 稳定业务错误码 |
| `message` | string | 必有 | `未认证` | 安全中文提示 |
| `traceId` | string | 必有 | `trace_example_002` | 请求关联标识 |
| `details` | object | 必有 | `{}` | 安全结构化详情，当前接口为空 |

错误处理必须区分内部同步失败和浏览器用户认证失败：Runtime 读取此接口的 `401/403` 只表示内部调用配置或范围问题，不得让前端清理仍有效的平台用户会话。

### 3.4 Complete example

#### 3.4.1 curl request

```bash
curl --request GET 'http://127.0.0.1:8080/api/internal/nexum/mcps/active' \
  --header 'Authorization: Bearer <RUNTIME_SERVICE_TOKEN>' \
  --header 'X-Nexum-Platform-Id: company-demo' \
  --header 'Accept: application/json'
```

#### 3.4.2 Raw HTTP request

```http
GET /api/internal/nexum/mcps/active HTTP/1.1
Host: 127.0.0.1:8080
Authorization: Bearer <RUNTIME_SERVICE_TOKEN>
X-Nexum-Platform-Id: company-demo
Accept: application/json
```

#### 3.4.3 Success response

```http
HTTP/1.1 200 OK
Content-Type: application/json

{"code":"OK","message":"操作成功","data":{"platformId":"company-demo","revision":3,"servers":[]}}
```

#### 3.4.4 Typical failure response

```http
HTTP/1.1 401 Unauthorized
Content-Type: application/json

{"errorCode":"UNAUTHORIZED","message":"未认证","traceId":"trace_example_002","details":{}}
```

## 4. 错误码

| 错误码 | HTTP | 含义 |
| --- | ---: | --- |
| `MCP_INVALID_RESOURCE` | 400 | JSON/YAML、传输协议或安全边界不合法 |
| `MCP_NOT_FOUND` | 404 | 资源不存在或不属于当前平台 |
| `MCP_INVALID_STATE` | 409 | 当前生命周期不允许该操作 |
| `MCP_VERSION_CONFLICT` | 409 | 资源已被其他操作更新 |
| `UNAUTHORIZED` | 401 | Runtime 服务令牌缺失、错误，或 Backend 未配置服务令牌 |
| `FORBIDDEN` | 403 | Runtime 声明的平台范围缺失、错误或与 Backend 不一致 |
