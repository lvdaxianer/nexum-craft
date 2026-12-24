# 审计与 Token 用量接口

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 审计与 Token 用量（`audit`） |
| 文档路径 | `apis/audit.md` |
| 模块职责 | 接收 Nexum Runtime 的 `run.usage` 事件，提供 Token 排行榜统计和登录/操作审计查询 |
| 基础 URL / 版本 | Spring Boot 同源服务；内部接收端点不属于浏览器公共 API |
| 通用认证与约定 | 内部端点使用 Runtime 与 Spring 共享的 Bearer 密钥；浏览器查询端点使用用户 Bearer Token，并分别要求 `menu:audit:token-usage` 或 `menu:audit:logs`；成功响应使用 `ApiResponse`，错误响应使用统一 `ApiErrorResponse` |

### 1.1 Controller/route 覆盖表

| Controller / 路由归属 | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `TokenUsageIngestionController` | `POST /api/internal/nexum/token-usage` | [接收 Token 用量事件](#2-接收-token-用量事件) | 已覆盖 |
| `TokenUsageQueryController` | `GET /api/v1/audit/token-usage` | [查询 Token 排行榜](#3-查询-token-排行榜) | 已覆盖 |
| `AuditLogQueryController` | `GET /api/v1/audit/logs` | [查询登录/操作审计记录](#4-查询登录操作审计记录) | 已覆盖 |
| `AuditLogQueryController` | `GET /api/v1/audit/logs/{id}` | [查询审计详情](#5-查询审计详情) | 已覆盖 |

## 2. 接收 Token 用量事件

### 2.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | Runtime Token 用量事件接收 |
| 接口用途 | 接收 `nexum-ai@1.1.2` 的 `run.usage` Plugin Hook 事件并保存明细 |
| 业务场景 | Runtime 创建 Session 后激活 `token-usage` Plugin；每次运行结算后由 Hook 调用本端点 |
| 权限要求 | 仅 Runtime 内部共享 Bearer 密钥；浏览器用户凭证不适用；事件上下文中的用户、项目、工作区必须属于同一平台 |
| 幂等性 | 幂等；唯一键为 `platform_id + eventID + runID`，重复事件返回已存在记录且不重复落库 |
| 版本 | 当前内部协议 `nexum.plugin-hook.v1` |

### 2.2 请求定义

#### 2.2.1 Method and URL

```http
POST /api/internal/nexum/token-usage
```

| 项目 | 内容 |
| --- | --- |
| Method | `POST` |
| URL | Spring Boot 同源服务的内部路径 |
| Content-Type | `application/json` |
| Accept | `application/json` |

#### 2.2.2 Query parameters

不适用。该端点不接受筛选、分页或排序参数。

#### 2.2.3 Request headers

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <RUNTIME_USAGE_SINK_TOKEN>` | `Bearer <RUNTIME_USAGE_SINK_TOKEN>` | Runtime 与 Spring 的内部共享密钥 | 返回 `401 UNAUTHORIZED` |
| `Content-Type` | 是 | `application/json` | `application/json` | 事件编码 | 返回 `415` 或统一校验错误 |

#### 2.2.4 requestBody

顶层请求体是 `nexum.plugin-hook.v1` 事件信封。`extensionContext` 由平台服务端注入，不能由浏览器调用方提供。

```json
{
  "protocol": "nexum.plugin-hook.v1",
  "eventID": "event_01HXYZ",
  "eventType": "run.usage",
  "occurredAt": "2026-12-06T10:00:00Z",
  "sessionID": "session_01HXYZ",
  "runID": "run_01HXYZ",
  "extensionContext": {
    "platformId": "platform-1",
    "userId": "00000000-0000-0000-0000-000000000007",
    "projectId": "00000000-0000-0000-0000-000000000001",
    "workspaceId": "00000000-0000-0000-0000-000000000002"
  },
  "data": {
    "modelCalls": 2,
    "promptTokens": 1200,
    "completionTokens": 300,
    "contextTokens": 1800
  }
}
```

| 字段路径 | 类型 | 必填 | 约束 | 说明 |
| --- | --- | --- | --- | --- |
| `protocol` | string | 是 | 固定为 `nexum.plugin-hook.v1` | Hook 协议版本 |
| `eventID` | string | 是 | 1-128 字符 | 事件幂等标识 |
| `eventType` | string | 是 | 固定为 `run.usage` | 只接收运行用量事件 |
| `occurredAt` | string | 是 | ISO-8601 时间 | Runtime 事件发生时间，按 UTC 保存 |
| `sessionID` | string | 是 | 1-128 字符 | Nexum Session 标识 |
| `runID` | string | 是 | 1-128 字符 | Nexum Run 标识 |
| `extensionContext.platformId` | string | 是 | 非空 | 平台范围 |
| `extensionContext.userId` | string | 是 | UUID | 当前用户主键 |
| `extensionContext.projectId` | string | 是 | UUID | 当前项目主键 |
| `extensionContext.workspaceId` | string | 是 | UUID | 当前工作区主键 |
| `data.modelCalls` | integer | 是 | `>= 0` | 模型调用次数 |
| `data.promptTokens` | integer/null | 否 | `>= 0` | Provider 输入 Token；缺失时保存为空 |
| `data.completionTokens` | integer/null | 否 | `>= 0` | Provider 输出 Token；缺失时保存为空 |
| `data.contextTokens` | integer/null | 否 | `>= 0` | Runtime 上下文 Token 估算；缺失时保存为空 |
| `data.totalTokens` | integer/null | 否 | `>= 0` | 可选总量；若缺失且输入/输出均存在则由服务计算 |

### 2.3 响应定义

#### 2.3.1 Response overview

| HTTP 状态码 | 业务含义 | 触发条件 | 调用方处理 |
| --- | --- | --- | --- |
| `202 Accepted` | 已接收 | 事件已保存或命中幂等记录 | 结束本次投递 |
| `400 Bad Request` | 事件非法 | 协议、上下文、UUID、时间或 Token 字段不合法 | 修正 Runtime 配置或事件后重试 |
| `401 Unauthorized` | 内部密钥无效 | Bearer 密钥缺失或不匹配 | 检查 Runtime 与 Spring 的共享密钥 |
| `409 Conflict` | 事件写入冲突 | 幂等键冲突且无法读取已存在记录 | 按 Runtime Hook 重试策略处理 |
| `500 Internal Server Error` | 服务端错误 | 数据库或未预期异常 | 保留事件并按受控重试策略处理 |

#### 2.3.2 Success response

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {"accepted": true}
}
```

#### 2.3.3 Error response

错误响应使用统一结构：`errorCode`、中文 `message`、`traceId` 和安全的 `details`。不会返回 Token、共享密钥、堆栈或数据库字段详情。

### 2.4 Complete example

```bash
curl --request POST 'https://platform.example/api/internal/nexum/token-usage' \
  --header 'Authorization: Bearer <RUNTIME_USAGE_SINK_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{
    "protocol":"nexum.plugin-hook.v1",
    "eventID":"event_01HXYZ",
    "eventType":"run.usage",
    "occurredAt":"2026-12-06T10:00:00Z",
    "sessionID":"session_01HXYZ",
    "runID":"run_01HXYZ",
    "extensionContext":{
      "platformId":"platform-1",
      "userId":"00000000-0000-0000-0000-000000000007",
      "projectId":"00000000-0000-0000-0000-000000000001",
      "workspaceId":"00000000-0000-0000-0000-000000000002"
    },
    "data":{"modelCalls":2,"promptTokens":1200,"completionTokens":300}
  }'
```

## 3. 查询 Token 排行榜

### 3.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 当前用户 Token 用量统计与项目排行 |
| 接口用途 | 按上海时区自然日、月、年统计当前用户的 Token 消耗，并按项目降序排行 |
| 权限要求 | 需要当前平台有效用户 Bearer 会话；未认证返回 `401 UNAUTHORIZED` |
| 当前范围 | 当前版本只允许查询当前登录用户；`userId` 只能等于当前用户，后续多人场景再扩展管理员视图 |
| 时间语义 | `date` 未传时使用服务当前日期；数据库使用 UTC 时间范围查询，响应同时返回 `from`/`to` |

### 3.2 请求定义

#### 3.2.1 Method and URL

```http
GET /api/v1/audit/token-usage
```

#### 3.2.2 Query parameters

| 参数 | 必填 | 类型/默认值 | 说明 |
| --- | --- | --- | --- |
| `period` | 否 | `DAY` | `DAY`、`MONTH` 或 `YEAR` |
| `date` | 否 | `yyyy-MM-dd` | 统计锚点；月/年会自动归一到当月/当年第一天 |
| `projectId` | 否 | UUID | 只统计指定项目；必须属于当前平台 |
| `userId` | 否 | UUID | 只能传当前登录用户 ID |
| `workspaceId` | 否 | UUID | 只统计指定工作区；必须属于当前平台 |
| `page` | 否 | `1` | 项目排行页码，从 1 开始 |
| `pageSize` | 否 | `20` | 项目排行页大小，范围 `1-100` |

### 3.3 响应定义

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "period": "DAY",
    "timezone": "Asia/Shanghai",
    "from": "2026-12-05T16:00:00Z",
    "to": "2026-12-06T16:00:00Z",
    "currentUser": {
      "promptTokens": 1200,
      "completionTokens": 300,
      "contextTokens": 1800,
      "totalTokens": 1500,
      "modelCalls": 2,
      "eventCount": 1
    },
    "projects": {
      "items": [{
        "rank": 1,
        "projectId": "00000000-0000-0000-0000-000000000001",
        "projectName": "主项目",
        "promptTokens": 1200,
        "completionTokens": 300,
        "contextTokens": 1800,
        "totalTokens": 1500,
        "modelCalls": 2,
        "eventCount": 1
      }],
      "page": 1,
      "pageSize": 20,
      "total": 1,
      "totalPages": 1
    }
  }
}
```

项目排行按 `totalTokens DESC`、项目 ID 升序稳定排序；没有数据时返回零值 `currentUser` 和空的 `projects.items`。

### 3.4 Complete example

```bash
curl --request GET \
  'https://platform.example/api/v1/audit/token-usage?period=MONTH&date=2026-12-06&page=1&pageSize=20' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
```

## 4. 查询登录/操作审计记录

```http
GET /api/v1/audit/logs?type=OPERATION&keyword=项目&page=1&pageSize=20&result=SUCCESS
```

| 参数 | 类型 | 必填 | 默认值/范围 | 说明 |
| --- | --- | --- | --- | --- |
| `keyword` | string | 否 | 空，最多 128 字符 | 匹配操作者、动作、对象、对象标识和详情 |
| `result` | string | 否 | 空 | `SUCCESS` 或 `FAILED` |
| `type` | enum | 否 | 空 | `LOGIN` 登录日志或 `OPERATION` 操作日志；空值查询全部 |
| `page` | integer | 否 | `1`，`>=1` | 页码 |
| `pageSize` | integer | 否 | `20`，`1-100` | 单页上限 |

接口要求 `platform:user:manage`，只返回当前平台记录，并按创建时间倒序稳定分页。敏感详情中的 password、token、secret 和 apiKey 值会替换为 `[REDACTED]`。

列表与详情记录返回统一的 `data` 包络，记录字段包括：

| 字段 | 说明 |
| --- | --- |
| `auditType` | `LOGIN` 或 `OPERATION` |
| `actorName` / `actorAccount` | 操作者展示名和账号快照；登录失败也保留提交的账号，不保存密码 |
| `actionLabel` | 后端生成的中文动作名称；历史记录缺失时按动作目录回退 |
| `targetTypeLabel` / `targetName` | 后端生成的中文对象类型和对象名称 |
| `clientIp` / `userAgent` | 受控请求来源地址和设备 User-Agent |
| `result` | `SUCCESS` 或 `FAILED` |
| `traceId` / `details` | 链路标识与脱敏后的结构化详情 |

## 5. 查询审计详情

```http
GET /api/v1/audit/logs/00000000-0000-0000-0000-000000000010
```

成功返回单条审计记录，字段与列表项一致。记录不存在或不属于当前平台时返回 `404 NOT_FOUND`；未认证返回 `401 UNAUTHORIZED`；无管理权限返回 `403 FORBIDDEN`。

```bash
curl --request GET 'https://platform.example/api/v1/audit/logs?type=LOGIN&page=1&pageSize=20&result=SUCCESS' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
curl --request GET 'https://platform.example/api/v1/audit/logs/00000000-0000-0000-0000-000000000010' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
```
