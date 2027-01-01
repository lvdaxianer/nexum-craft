# 会话模式 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 会话管理（`session-management`） |
| 文档路径 | `apis/session-management.md` |
| 模块职责 | 管理独立快速会话、临时工作区元数据、标签、归档和恢复；提供同源 Runtime 会话桥接代理与跨来源并行会话监控聚合摘要 |
| 基础 URL / 版本 | `/api/v1` |
| 认证与隔离 | 常规会话端点要求已认证 Bearer Access Token 和 `menu:sessions`；跨来源监控端点 `GET /session-monitors` 允许 `menu:sessions` 或 `menu:projects` 任一菜单权限；服务端均按当前平台 `platformId`、当前用户 `id`（平台管理员按平台范围）做资源归属校验 |

### 1.1 Controller / route 覆盖表

| Controller | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `ConversationSessionController` | `POST /api/v1/sessions` | [创建快速会话](#31-创建快速会话) | 已覆盖 |
| `ConversationSessionController` | `GET /api/v1/sessions` | [查询会话列表](#32-查询会话列表) | 已覆盖 |
| `ConversationSessionController` | `GET /api/v1/sessions/{id}` | [查询会话详情](#33-查询会话详情) | 已覆盖 |
| `ConversationSessionController` | `PATCH /api/v1/sessions/{id}` | [手动重命名](#34-手动重命名) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/archive` | [归档和恢复](#35-归档和恢复) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/restore` | [归档和恢复](#35-归档和恢复) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/batch/archive` | [批量归档会话](#361-批量归档会话) | 已覆盖 |
| `ConversationSessionController` | `DELETE /api/v1/sessions/{id}` | [永久删除已归档会话](#36-永久删除已归档会话) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/batch/delete` | [批量删除已归档会话](#362-批量删除已归档会话) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/fork` | [Fork 会话](#37-fork-会话) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/personal-skills/sync` | [同步个人 Skill](#38-同步个人-skill) | 已覆盖 |
| `SessionBindingController` | `POST /api/v1/workspaces/{workspaceId}/session/personal-skills/sync` | [同步工作区会话个人 Skill](#39-同步工作区会话个人-skill) | 已覆盖 |
| `ConversationTagController` | `GET/POST /api/v1/session-tags`、`PATCH/DELETE /api/v1/session-tags/{id}` | [标签管理](#4-标签管理与绑定) | 已覆盖 |
| `ConversationTagController` | `PUT/DELETE /api/v1/session-tags/sessions/{sessionId}/tags/{tagId}` | [给会话添加或移除标签](#43-给会话添加或移除标签) | 已覆盖 |
| `ConversationSessionNexumBridgeController` | `ANY /api/v1/sessions/{sessionId}/nexum/**` | [会话同源 Chat/SSE 代理](#310-会话同源-chatsse-代理) | 已覆盖 |
| `SessionMonitorController` | `GET /api/v1/session-monitors` | [并行会话监控](#7-并行会话监控) | 已覆盖 |

除会话永久删除、标签删除和标签绑定使用 `204 No Content` 外，成功 JSON 使用统一的 `code/message/data` envelope；错误使用 `errorCode/message/traceId/details`，不返回堆栈或数据库信息。

## 2. 公共约定

- `Authorization: Bearer <ACCESS_TOKEN>` 必填；请求 Cookie：不适用。
- JSON 请求使用 `Content-Type: application/json`，响应使用 `application/json`。
- UUID 为资源标识；时间使用 UTC ISO-8601 字符串。
- `POST /sessions` 必须携带 `Idempotency-Key`，长度 1–128。相同用户、平台和 key 的相同请求返回原会话；相同 key 携带不同请求返回 `409 IDEMPOTENCY_CONFLICT`。
- 所有列表分页从 `page=0` 开始，`size` 默认 20、最大 100；排序字段为 `updatedAt`、`createdAt` 或 `lastMessageAt`，当前仅支持 `direction=desc`，同一时间使用 UUID 稳定排序。

## 3. 快速会话

### 3.1 创建快速会话

`POST /api/v1/sessions`

创建一个标题为“新会话”的平台会话元数据和独立临时工作区。Runtime 创建由会话 Runtime provisioner 执行；若 Runtime 失败，服务端清理目标工作区元数据并返回可重试错误。

请求体可省略；省略字段使用 `name=快速会话工作区`、`type=blank`、`branch=main`。

```http
POST /api/v1/sessions HTTP/1.1
Authorization: Bearer <ACCESS_TOKEN>
Idempotency-Key: quick-session-20261215-001
Content-Type: application/json
Accept: application/json

{"name":"代码排查","type":"blank","branch":"main","sessionPrompt":"请先说明计划"}
```

| 字段 | 类型 | 必填 | 约束 |
| --- | --- | --- | --- |
| `name` | string | 否 | 去首尾空白后最多 128 字符 |
| `type` | string | 否 | `git`、`folder`、`blank`；默认 `blank` |
| `branch` | string | 否 | 最多 128 字符；默认 `main` |
| `sessionPrompt` | string | 否 | 会话补充提示词，最多 10000 字符；平台目录规则优先 |

成功 `201`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "id": "<SESSION_ID>",
    "title": "新会话",
    "titleSource": "DEFAULT",
    "status": "ACTIVE",
    "workspaceId": "<WORKSPACE_ID>",
    "forkedFromId": null,
    "lastMessageAt": null,
    "updatedAt": "2026-12-15T14:00:00Z",
    "messageSummary": "",
    "tags": []
  }
}
```

`400 VALIDATION_ERROR` 表示请求体或幂等键非法；`401 UNAUTHORIZED` 表示未认证；`409 IDEMPOTENCY_CONFLICT` 表示 key 对应不同请求；`503 DELIVERY_NEXUM_UNAVAILABLE` 表示 Runtime 不可用且可重试。响应 Cookie：不适用。

### 3.2 查询会话列表

`GET /api/v1/sessions?q=&tagId=&status=&page=0&size=20&sort=updatedAt&direction=desc`

默认只返回当前用户的 `ACTIVE` 会话。归档管理页使用 `status=ARCHIVED`；`q` 匹配标题，`tagId` 必须属于当前用户。

列表是轻量卡片边界：服务端先分页读取会话元数据，再针对当前页会话 ID 一次批量读取标签关系和标签实体，并在内存中组装 `tags`；不会在每个会话的映射循环中重复查询。空页不会触发标签读取。卡片只返回标题、状态、工作区 ID、Fork 来源、时间、标签摘要和个人 Skill 版本，不返回 `messageSummary`、Runtime 状态、消息历史或完整上下文。

成功 `200`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "items": [{
      "id": "<SESSION_ID>",
      "title": "接口梳理",
      "titleSource": "MANUAL",
      "status": "ACTIVE",
      "workspaceId": "<WORKSPACE_ID>",
      "forkedFromId": null,
      "lastMessageAt": "2026-12-15T08:30:00Z",
      "updatedAt": "2026-12-15T08:30:00Z",
      "tags": [{"id": "<TAG_ID>", "name": "产品", "color": "#18a058"}],
      "personalSkillVersion": 1
    }],
    "page": 0,
    "size": 20,
    "totalElements": 0,
    "totalPages": 0,
    "hasNext": false
  }
}
```

分页参数越界或排序值非法返回 `400 VALIDATION_ERROR`；未知标签或未认证返回 `404 NOT_FOUND` 或 `401 UNAUTHORIZED`。响应 Cookie：不适用。

### 3.3 查询会话详情

`GET /api/v1/sessions/{id}`

路径参数 `{id}` 为会话 UUID。该接口是进入会话后的按 ID 惰性读取边界，成功返回完整会话元数据；资源不存在、跨用户或跨平台访问统一返回 `404 NOT_FOUND`，避免泄露资源存在性。前端列表切换通过会话 ID 激活 Runtime adapter；A 会话的迟到响应不会覆盖 B 会话，单个会话加载失败只显示当前会话的局部重试状态。

### 3.4 手动重命名

`PATCH /api/v1/sessions/{id}`

请求体：`{"title":"新的会话标题"}`。`title` 去首尾空白后不能为空且最多 255 字符。成功 `200`，并将 `titleSource` 设为 `MANUAL`；后续自动标题不得覆盖该值。

### 3.5 归档和恢复

- `POST /api/v1/sessions/{id}/archive`：成功 `200`，状态改为 `ARCHIVED`。
- `POST /api/v1/sessions/{id}/restore`：成功 `200`，状态改为 `ACTIVE`。

归档不删除 Runtime 历史或标签；普通列表默认排除归档会话，归档管理页用 `status=ARCHIVED` 查询。详情、更新或状态操作涉及不存在/非本人资源时返回 `404 NOT_FOUND`。Runtime 写入拒绝属于后续会话桥接接口的状态校验。

### 3.6 永久删除已归档会话

`DELETE /api/v1/sessions/{id}`

永久删除只允许对当前用户可见且状态为 `ARCHIVED` 的会话执行。服务端先校验工作区路径仍是平台为该会话分配的受控目录，再删除 Runtime 会话、会话标签关联、会话元数据和本地工作区目录；不会删除平台根目录之外的任何路径。删除成功返回 `204 No Content`，响应体和响应 Cookie：不适用。

该操作没有额外幂等键。重复删除已不存在的会话返回 `404 NOT_FOUND`；活动会话返回 `409 CONFLICT`，调用方必须先归档。Runtime 或工作区清理失败时返回对应可重试错误，数据库元数据会保留，调用方可重试同一 DELETE；路径越过平台边界返回 `403 PATH_OUT_OF_BOUND`，且不执行 Runtime 或磁盘删除。

```http
DELETE /api/v1/sessions/<SESSION_ID> HTTP/1.1
Authorization: Bearer <ACCESS_TOKEN>
Accept: application/json
```

成功响应：

```http
HTTP/1.1 204 No Content
```

### 3.6.1 批量归档会话

`POST /api/v1/sessions/batch/archive`

一次归档当前操作者可见的活动会话。平台管理员可操作当前平台范围内的会话；普通用户只能操作自己的会话。请求中的 ID 会去重，单次最多 50 个；资源不存在、跨平台/跨用户或已经归档的 ID 不会影响其他有效 ID，统一在 `failed` 中返回。该接口只操作会话元数据，不删除 Runtime 历史、工作区或标签。

请求头：`Authorization: Bearer <ACCESS_TOKEN>`、`Content-Type: application/json`、`Accept: application/json`；请求 Cookie：不适用；幂等键：不适用。

请求体：

```json
{"sessionIds":["<SESSION_ID_1>","<SESSION_ID_2>"]}
```

| 字段路径 | 类型 | 必填 | 约束 | 说明 |
| --- | --- | --- | --- | --- |
| `sessionIds` | array<UUID> | 是 | 至少 1 项，最多 50 项；元素不能为 null | 要归档的会话 ID；重复值按一个 ID 处理 |

成功 `200`（包括部分失败）：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "action": "ARCHIVE",
    "requestedCount": 2,
    "successIds": ["<SESSION_ID_1>"],
    "failed": [{
      "id": "<SESSION_ID_2>",
      "errorCode": "CONFLICT",
      "message": "仅活动会话允许归档"
    }]
  }
}
```

`requestedCount` 是去重后的处理数量；`successIds` 是实际归档成功的 ID；`failed` 是未成功 ID 及稳定错误码。`400 VALIDATION_ERROR` 表示请求体为空、没有 ID、ID 数量超过 50 或元素为 null；`401 UNAUTHORIZED` 表示未认证。响应 Cookie：不适用。

```bash
curl --request POST 'https://api.example.com/api/v1/sessions/batch/archive' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"sessionIds":["<SESSION_ID_1>","<SESSION_ID_2>"]}'
```

### 3.6.2 批量删除已归档会话

`POST /api/v1/sessions/batch/delete`

永久删除当前操作者可见且已经归档的会话。调用方必须在提交前展示明确的不可恢复确认。每个会话的 Runtime/工作区清理独立执行，清理失败的会话保留元数据并可通过相同 ID 重试；所有外部清理成功的会话随后在一个短数据库事务中批量删除标签关联、会话元数据和工作区元数据。

请求头、Cookie 和幂等键约定与批量归档相同。请求体结构和 50 项上限也相同，但 `sessionIds` 必须指向已归档会话；活动会话会作为 `CONFLICT` 放入 `failed`，不会被删除。

成功 `200`（包括部分失败）：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "action": "DELETE",
    "requestedCount": 2,
    "successIds": ["<SESSION_ID_1>"],
    "failed": [{
      "id": "<SESSION_ID_2>",
      "errorCode": "DELIVERY_NEXUM_UNAVAILABLE",
      "message": "Nexum Runtime 暂不可用"
    }]
  }
}
```

`NOT_FOUND`、`CONFLICT` 和 `DELIVERY_NEXUM_UNAVAILABLE` 等单项错误只影响对应 ID；请求级校验失败仍返回 `400 VALIDATION_ERROR`。`401 UNAUTHORIZED` 表示未认证。响应 Cookie：不适用。

```bash
curl --request POST 'https://api.example.com/api/v1/sessions/batch/delete' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"sessionIds":["<SESSION_ID_1>","<SESSION_ID_2>"]}'
```

### 3.7 Fork 会话

`POST /api/v1/sessions/{id}/fork`

Fork 只允许活动会话。服务端复制临时工作区内容，调用 Runtime Fork 复制完整消息历史，再复制源会话标签；请求必须携带新的 `Idempotency-Key`。重复请求返回同一个 Fork 会话，相同幂等键指向不同源会话返回 `409 IDEMPOTENCY_CONFLICT`。

请求体为空；成功返回 `201`，响应对象中的 `forkedFromId` 指向源会话。工作区复制、Runtime Fork 或平台保存失败时，服务端清理目标副本并保留源会话不变。

### 3.8 同步个人 Skill

`POST /api/v1/sessions/{id}/personal-skills/sync`

将当前用户“我的 Skill”集合同步到指定的活动快速会话。服务端按平台和用户维护单调递增的 `skillVersion`；个人 Skill 添加、删除或修改成功后递增。会话保存最近一次成功同步的 `skillVersion`，两者相同时直接短路返回，不重复下载、物化或调用 Runtime；fingerprint 仍作为兼容诊断字段返回。

版本变化时，服务端先在短读事务中读取版本和个人 Skill 快照，再在事务外把个人 Skill 包物化到会话工作区的 `.nexum/skills/personal/<resource-id>/v<version>/`，使用 Runtime 支持的 Session Skill 批量 `POST` 添加当前集合，并按会话保存的个人 Skill 名称快照发送 `DELETE` 停用已删除的个人 Skill，最后清理旧个人目录并在短写事务中保存新版本、指纹和名称快照。Runtime 调用期间不持有会话数据库锁；项目模板目录（例如 `.nexum/skills/template`）不属于个人来源，永远不会被该接口清理。空集合会停用上一轮登记的个人 Skill。

```http
POST /api/v1/sessions/<SESSION_ID>/personal-skills/sync HTTP/1.1
Authorization: Bearer <ACCESS_TOKEN>
Accept: application/json
```

成功 `200`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "sessionId": "<SESSION_ID>",
    "fingerprint": "<SHA256>",
    "changed": true,
    "skillVersion": 4
  }
}
```

`changed=false` 表示本次请求命中用户 Skill 版本短路；不是本人会话返回 `404 NOT_FOUND`，归档会话返回 `409 WORKSPACE_ARCHIVED`，工作区路径越界返回 `403 PATH_OUT_OF_BOUND`，个人 Skill 物化失败返回 `503 SKILL_PROVISION_FAILED`，Runtime 不可用返回 `503 DELIVERY_NEXUM_UNAVAILABLE`，同步期间用户版本发生变化返回 `409 CONFLICT`。上述失败不会保存新版本、指纹或名称快照，客户端可以安全重试。Runtime 单次同步有界在约 8 秒内结束，不会无限等待。

### 3.9 同步工作区会话个人 Skill

#### 3.9.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 同步工作区会话个人 Skill |
| 接口用途 | 将当前用户“我的 Skill”集合注入项目工作区对应的 Runtime 会话 |
| 业务场景 | 工作区会话首次打开、刷新或同步失败后重试；聊天代理在同步成功前不开放 |
| 权限要求 | Bearer Access Token；当前用户必须拥有该工作区，且项目与工作区均未归档 |
| 幂等性 | 用户 `skillVersion` 幂等；相同版本只返回 `changed=false`，不重复物化或替换 Runtime 来源 |
| 版本 | `/api/v1` |

#### 3.9.2 请求定义

`POST /api/v1/workspaces/{workspaceId}/session/personal-skills/sync`

| 项目 | 内容 |
| --- | --- |
| Content-Type | 请求体不适用 |
| Accept | `application/json` |
| Path parameter `{workspaceId}` | UUID，必填，目标工作区标识 |
| Query parameters | 不适用 |
| Request headers | `Authorization: Bearer <ACCESS_TOKEN>` 必填；`Content-Type` 不适用；`Idempotency-Key` 不适用 |
| Request cookies | 不适用 |
| Request body | 不适用；个人 Skill 从当前用户“我的 Skill”服务端集合读取，不接受客户端路径或 Skill 列表 |

服务端按当前用户与平台锁定工作区会话绑定，使用服务端计算的项目/工作区路径物化 Skill。客户端不能通过请求体覆盖 Runtime 会话 ID、项目 ID 或文件系统路径。

#### 3.9.3 响应定义

| HTTP 状态码 | 业务含义 | 调用方处理 |
| --- | --- | --- |
| `200 OK` | 同步完成或命中指纹短路 | `changed=true` 时刷新会话状态；`false` 可直接继续聊天 |
| `401 UNAUTHORIZED` | Access Token 缺失或失效 | 重新认证 |
| `404 NOT_FOUND` | 工作区或会话绑定不属于当前用户/平台 | 停止当前会话并刷新工作区列表 |
| `409 WORKSPACE_ARCHIVED` | 工作区已归档 | 先恢复工作区，再重试 |
| `403 PATH_OUT_OF_BOUND` | 服务端工作区路径越过平台根目录 | 不自动重试并联系管理员 |
| `503 SKILL_PROVISION_FAILED` / `DELIVERY_NEXUM_UNAVAILABLE` | Skill 物化或 Runtime 替换失败 | 保持聊天阻塞，按原工作区重试 |

成功响应 `200`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "workspaceId": "<WORKSPACE_ID>",
    "fingerprint": "<PERSONAL_SKILL_FINGERPRINT>",
    "changed": true,
    "skillVersion": 4
  }
}
```

| 字段路径 | 类型 | 必有/可选 | nullable | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `code` | string | 必有 | 否 | `OK` | 统一业务结果码 |
| `message` | string | 必有 | 否 | `操作成功` | 统一响应消息 |
| `data.workspaceId` | UUID string | 必有 | 否 | `<WORKSPACE_ID>` | 已同步的工作区 |
| `data.fingerprint` | string | 必有 | 否 | `<PERSONAL_SKILL_FINGERPRINT>` | 服务端计算的个人 Skill 集合指纹 |
| `data.changed` | boolean | 必有 | 否 | `true` | 是否实际替换了 Runtime Skill 来源 |
| `data.skillVersion` | number | 必有 | 否 | `4` | 当前用户个人 Skill 集合版本；会话成功确认的版本 |

失败响应使用统一错误 envelope，包含稳定 `errorCode`、安全 `message`、可选 `details` 和 `traceId`；不返回 Access Token、私钥、Skill 内容或服务器绝对路径。响应 Cookie：不适用。

#### 3.9.4 Complete example

```bash
curl --request POST 'https://api.example.com/api/v1/workspaces/<WORKSPACE_ID>/session/personal-skills/sync' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "workspaceId": "<WORKSPACE_ID>",
    "fingerprint": "<PERSONAL_SKILL_FINGERPRINT>",
    "changed": false,
    "skillVersion": 4
  }
}
```

### 3.10 会话同源 Chat/SSE 代理

`ANY /api/v1/sessions/{sessionId}/nexum/**`

浏览器只访问 Spring 同源路径；服务端校验当前用户归属、平台会话状态和 Runtime Session ID 白名单后，使用服务端 Runtime 凭据转发请求。`GET` 历史、状态和 SSE 事件会保留 `Last-Event-ID`，事件中的最大 `sequence` 会保存为会话 checkpoint。只读元数据白名单额外放行 `GET /api/experimental/nexum/attachment-limits`（供 Chat Surface 1.3.0 读取单文件与批量附件上限，非 `GET` 拒绝）；会话级 `interactions`、`goals` 等路径仍须匹配当前绑定的 Runtime Session ID。

归档会话仍允许历史读取和事件订阅，但拒绝 prompt、终端、文件和其他非 `GET/HEAD` 写操作，返回 `409 DELIVERY_INVALID_STATE`；跨用户、错误 Runtime Session ID 或不在白名单内的路径同样被拒绝。

## 4. 标签管理与绑定

### 4.1 标签列表和创建

- `GET /api/v1/session-tags`：返回当前用户标签数组，按名称升序。
- `POST /api/v1/session-tags`：创建标签，成功 `201`。

请求体：

```json
{"name":"重点","color":"#13a866"}
```

`name` 必填且最多 64 字符，同一用户名称大小写不敏感唯一；`color` 必填且最多 32 字符。重复名称返回 `409 CONFLICT`。

### 4.2 重命名和删除标签

- `PATCH /api/v1/session-tags/{id}`：使用同一请求体修改名称和颜色，成功 `200`。
- `DELETE /api/v1/session-tags/{id}`：成功 `204 No Content`。

删除只先解除所有会话关联，再删除标签；不会删除会话或消息历史。

### 4.3 给会话添加或移除标签

- `PUT /api/v1/session-tags/sessions/{sessionId}/tags/{tagId}`：成功 `204`。
- `DELETE /api/v1/session-tags/sessions/{sessionId}/tags/{tagId}`：成功 `204`。

请求体、查询参数和 Cookie：不适用。会话和标签必须都属于当前用户，否则返回 `404 NOT_FOUND`；重复绑定保持幂等，不会创建重复关联。

## 5. 完整错误响应

```json
{
  "errorCode": "VALIDATION_ERROR",
  "message": "参数校验失败",
  "traceId": "<TRACE_ID>",
  "details": {"field": "title", "reason": "标题不能为空且长度不能超过 255 个字符"}
}
```

常见错误：`400 VALIDATION_ERROR`、`401 UNAUTHORIZED`、`404 NOT_FOUND`、`409 CONFLICT`、`409 IDEMPOTENCY_CONFLICT`、`503 DELIVERY_NEXUM_UNAVAILABLE`。未知内部错误使用 `500 INTERNAL_ERROR`；调用方应保存 `traceId`，不要依赖中文 `message` 做分支判断。

## 6. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/sessions' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Idempotency-Key: quick-session-20261215-001' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"name":"代码排查","type":"blank","branch":"main"}'
```

查询活动会话：

```bash
curl --request GET 'http://localhost:8080/api/v1/sessions?status=ACTIVE&page=0&size=20&sort=updatedAt&direction=desc' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

## 7. 并行会话监控

`GET /api/v1/session-monitors`

### 7.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询并行会话监控列表 |
| 接口用途 | 为全局常驻会话小卡片一次返回项目工作区会话与独立快速会话合并后的真实运行/待处理/最近活跃摘要，供前端点击后重新打开对应会话抽屉 |
| 业务场景 | 已登录平台布局初始化、每约 5 秒可见态轮询、会话状态事件触发对齐；只读聚合，不改变会话状态或任务生命周期 |
| 权限要求 | Bearer Access Token 必填；菜单权限 `menu:sessions` 或 `menu:projects` 任一即可（平台超级管理员直接放行）。普通用户仅返回本人未归档项目下的活动工作区绑定与本人未归档快速会话；平台管理员返回当前平台范围内两类活动记录；均排除已归档绑定/项目/工作区和已删除项目 |
| 幂等性 | 只读幂等（同一时刻下游状态随任务推进自然变化）；GET 无副作用，不需要 `Idempotency-Key` |
| 版本 | `/api/v1` |

分页说明：参数 `page` 从 **0** 开始，`size` 范围为 1–10（默认 10）。`hasNext` 表示服务端有界候选窗口（每来源按最近更新时间取前 16 条、合并封顶 32 条候选）排序后是否还有下一页；前端小卡片固定请求 `page=0&size=10` 展示最多 10 条，不依赖全表 `total`。排序顺序为：`WAITING_APPROVAL` → `WAITING_QUESTION` → `RUNNING` → `FAILED` → `COMPLETED`/`CANCELLED` → `IDLE`，同优先级按 `updatedAt` 倒序、再以 `key` 字典序稳定排列。

### 7.2 请求定义

#### 7.2.1 Method and URL

```http
GET https://api.example.com/api/v1/session-monitors
```

| 项目 | 内容 |
| --- | --- |
| Method | `GET` |
| URL | `/api/v1/session-monitors`（基础 URL `/api/v1`，无路径占位符） |
| Content-Type | 不适用（GET 无请求体） |
| Accept | `application/json` |

#### 7.2.2 param

##### Path parameters

Path 参数：不适用。

##### Query parameters

| 参数名 | 类型 | 必填 | 默认值 | 格式/范围/枚举 | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| `page` | integer | 否 | `0` | `>= 0` 整数 | `0` | 页码，从 0 开始 |
| `size` | integer | 否 | `10` | 整数，最小 1、最大 10 | `10` | 每页返回条数上限 |
| `recentKeys` | string 或 string 数组 | 否 | 无 | 最多 10 个；元素格式为 `workspace:<uuid>` 或 `quick:<uuid>`，支持逗号分隔或重复参数 | `quick:<uuid1>,workspace:<uuid2>` | 最近打开目标过滤键（用于「最近打开」分组）；作为只读筛选元信息放在 query 中，不放在 body |

##### Form or other parameters

表单或其他参数：不适用。

#### 7.2.3 Request headers

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <ACCESS_TOKEN>` | `Bearer <ACCESS_TOKEN>` | Bearer 身份认证 | 缺失/失效返回 `401 UNAUTHORIZED` |
| `Accept` | 否 | `application/json` | `application/json` | 期望 JSON 响应 | 默认按 JSON 返回 |
| `X-Trace-Id` | 否 | 1–64 位字母数字开头，可含 `._-` | `monitor-trace-001` | 合法时透传链路追踪标识 | 非法或超长时服务端生成新 traceId |

`Idempotency-Key`：不适用（只读 GET）。

#### 7.2.4 Request cookies

请求 Cookie：不适用。

#### 7.2.5 requestBody

请求体：不适用（GET 请求不携带 body）。

### 7.3 响应定义

#### 7.3.1 Response overview

| HTTP 状态码 | 业务错误码 | 业务含义 | 触发条件 | 调用方处理 |
| --- | --- | --- | --- | --- |
| `200 OK` | `OK`（envelope `code`） | 查询成功（含部分下游降级） | 参数与权限通过；即使 Runtime 部分/全部不可用也返回本状态 | 读取 `data.items` 增量更新小卡片 |
| `400 Bad Request` | `VALIDATION_ERROR` | 分页参数或最近键数量越界 | `size` <1 或 >10、`page` <0 或非整数、`recentKeys` 值数量 >10 | 修正 `page`/`size`/`recentKeys` 后重试，不重发原非法值 |
| `401 Unauthorized` | `UNAUTHORIZED` | 未认证或 Access Token 失效 | 未携带 Token 或 Token 无效 | 走既有 token 刷新或重新登录流程 |
| `403 Forbidden` | `FORBIDDEN` | 已认证但无菜单权限 | 既无 `menu:sessions` 也无 `menu:projects`（非超管） | 停止请求监控接口，不循环重试 |
| `500 Internal Server Error` | `INTERNAL_ERROR` | 平台内部或数据库查询异常 | 非预期内部错误（下游 Runtime 单点失败不会触发） | 保留旧列表并按指数退避重试，带 `traceId` 报障 |

#### 7.3.2 Response headers

| Header | 出现条件 | 示例 | 用途 |
| --- | --- | --- | --- |
| `Content-Type` | 所有 JSON 响应 | `application/json` | 响应媒体类型 |
| `X-Trace-Id` | 所有响应（`TraceIdFilter` 统一回写） | `monitor-trace-001` | 与响应体错误 `traceId` 及日志 `traceId` 对齐排障 |

#### 7.3.3 Response cookies

响应 Cookie：不适用。

#### 7.3.4 Success response

成功响应体媒体类型：`application/json`，外层统一 `code/message/data` envelope。完整示例（同时包含两类来源）：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "items": [
      {
        "key": "quick:9b7c9d10-1111-4222-8333-444455556666",
        "kind": "QUICK",
        "projectId": null,
        "workspaceId": null,
        "conversationSessionId": "9b7c9d10-1111-4222-8333-444455556666",
        "title": "订单查询慢 SQL 排查",
        "status": "WAITING_APPROVAL",
        "progressText": "bash psql readonly -c EXPLAIN ANALYZE",
        "pendingCount": 1,
        "taskStartedAt": null,
        "updatedAt": "2026-12-26T12:05:00Z",
        "lastSequence": 48,
        "stale": false
      },
      {
        "key": "workspace:1a2b3c40-7777-4888-8999-000011112222",
        "kind": "WORKSPACE",
        "projectId": "3d4e5f60-3333-4333-8444-555566667777",
        "workspaceId": "1a2b3c40-7777-4888-8999-000011112222",
        "conversationSessionId": null,
        "title": "测试git 以及 fork",
        "status": "RUNNING",
        "progressText": "任务运行中",
        "pendingCount": 0,
        "taskStartedAt": "2026-12-26T12:03:20Z",
        "updatedAt": "2026-12-26T12:04:58Z",
        "lastSequence": 120,
        "stale": false
      }
    ],
    "page": 0,
    "pageSize": 10,
    "hasNext": false,
    "recentItems": []
  }
}
```

| 字段路径 | 类型 | 必有/可选 | nullable | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `code` | string | 必有 | 否 | `OK` | 统一成功业务码 |
| `message` | string | 必有 | 否 | `操作成功` | 统一成功提示 |
| `data.items` | array<object> | 必有 | 否 | 见示例 | 当前页监控项，长度 ≤ `size`（且 ≤10） |
| `data.items[].key` | string | 必有 | 否 | `workspace:<uuid>` 或 `quick:<uuid>` | 稳定唯一键，前端增量合并与 KeepAlive/热槽定位使用 |
| `data.items[].kind` | string 枚举 | 必有 | 否 | `WORKSPACE` | `WORKSPACE`（项目工作区会话）或 `QUICK`（独立快速会话） |
| `data.items[].projectId` | UUID string | 必有 | 是 | `<PROJECT_ID>` | 仅 `kind=WORKSPACE` 非空；`QUICK` 为 `null` |
| `data.items[].workspaceId` | UUID string | 必有 | 是 | `<WORKSPACE_ID>` | 仅 `kind=WORKSPACE` 非空；`QUICK` 必为 `null`（绝不传临时工作区 ID） |
| `data.items[].conversationSessionId` | UUID string | 必有 | 是 | `<QUICK_SESSION_ID>` | 仅 `kind=QUICK` 非空（快速会话平台 ID）；`WORKSPACE` 为 `null` |
| `data.items[].title` | string | 必有 | 否 | `订单查询慢 SQL 排查` | 工作区名称或快速会话标题 |
| `data.items[].status` | string 枚举 | 必有 | 否 | `RUNNING` | `WAITING_APPROVAL`、`WAITING_QUESTION`、`RUNNING`、`FAILED`、`COMPLETED`、`CANCELLED`、`IDLE` |
| `data.items[].progressText` | string | 必有 | 否 | `任务运行中` | 一句进展摘要（审批摘要、问题摘要或活动 Goal `progress`，服务端截断至 ≤120 字符，不伪造百分比） |
| `data.items[].pendingCount` | integer | 必有 | 否 | `0` | `pendingPermissions + pendingQuestions` 数量（≥0） |
| `data.items[].taskStartedAt` | ISO-8601 string | 必有 | 是 | `2026-12-26T12:03:20Z` | Runtime 当前任务开始时间，无任务时为 `null` |
| `data.items[].updatedAt` | ISO-8601 UTC string | 必有 | 否 | `2026-12-26T12:04:58Z` | 候选最近活动时间（快速会话取 `lastMessageAt` 与 `updatedAt` 较晚者） |
| `data.items[].lastSequence` | long integer | 必有 | 否 | `120` | Runtime 快照的 `lastSequence`（≥0），供前端订阅游标参考 |
| `data.items[].stale` | boolean | 必有 | 否 | `false` | `true` 表示本次下游超时/失败而复用了最近成功快照；前端可弱化显示但不删行 |
| `data.page` | integer | 必有 | 否 | `0` | 实际请求的页码（0 起始） |
| `data.pageSize` | integer | 必有 | 否 | `10` | 实际请求的每页条数 |
| `data.hasNext` | boolean | 必有 | 否 | `false` | 有界候选池排序后是否还有下一页 |
| `data.recentItems` | array<object> | 必有 | 否 | `[]` | 按规范化 `recentKeys` 请求顺序排列的可访问最近目标监控项；元素字段与 `data.items[]` 完全相同；未传 `recentKeys` 或全部不可访问/无权限时为空数组 |
| `data.recentItems[]` | object | 必有 | 否 | 同 `data.items[]` | 字段定义同 `data.items[]`；不存在、已归档、已删除或不属于当前主体的目标 key 会被服务端静默排除，不会出现在本数组中 |

响应安全与降级约定：响应不包含 Runtime 管理令牌、Runtime 内部地址或物理目录路径，也不直接返回 Runtime 原始 `sessionId` 字符串字段（目标解析由前端走工作区绑定接口或快速会话 ID）。服务端对相同 `(platformId, actorId, platformWide, page, size, recentKeys)`（其中 `recentKeys` 为规范化去重后的小写 UUID 键列表）有带抖动的约 2.5 秒短 TTL 缓存与单飞重载。单次请求会把基础候选与 `recentKeys` 定向查询到的归属内候选按稳定键去重后合并，只做一次有界并发 Runtime 状态聚合，因此 `recentItems` 中的重叠会话不会重复拉取 `/state`；定向查询 SQL 同样带 `platformId`、未归档、`ACTIVE` 与 `ownerId` 约束，多个标签页同时轮询不会线性放大 Runtime 压力。下游 Runtime 调用使用非阻塞 `sendAsync` 事件循环客户端，专用信号量并发上限 8，连接超时 800ms、请求超时 1200ms、单次整体超时 1400ms、整批等待预算 1800ms；单个会话失败/超时时复用最近成功快照并设 `stale=true`（无历史快照的失败候选跳过），整批异常/超时最多降级为空 `items` 并返回 `200`，调用方仍按本地退避策略重试。

#### 7.3.5 Error response

```json
{
  "errorCode": "VALIDATION_ERROR",
  "message": "参数校验失败",
  "traceId": "<TRACE_ID>",
  "details": {
    "size": "参数不合法"
  }
}
```

| 字段路径 | 类型 | 必有/可选 | nullable | 说明 |
| --- | --- | --- | --- | --- |
| `errorCode` | string | 必有 | 否 | 机器可读稳定错误码：`VALIDATION_ERROR`、`UNAUTHORIZED`、`FORBIDDEN`、`INTERNAL_ERROR` |
| `message` | string | 必有 | 否 | 面向调用方的安全中文提示，不含堆栈或上游原始 body |
| `traceId` | string | 必有 | 否 | 请求链路标识，供排障查询 |
| `details` | object | 按实现 | 否 | 参数校验时含校验属性路径到原因（`参数不合法`）的映射（如 `size` 或 `list.size`）；其它错误按全局错误结构返回 |

### 7.4 可运行示例（curl 与对应响应）

请求：

```bash
curl --request GET 'http://localhost:8080/api/v1/session-monitors?page=0&size=10' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

对应 `200 OK` 响应（与上方 `7.3.4` 同一数据契约）：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "items": [
      {
        "key": "quick:9b7c9d10-1111-4222-8333-444455556666",
        "kind": "QUICK",
        "projectId": null,
        "workspaceId": null,
        "conversationSessionId": "9b7c9d10-1111-4222-8333-444455556666",
        "title": "订单查询慢 SQL 排查",
        "status": "WAITING_APPROVAL",
        "progressText": "bash psql readonly -c EXPLAIN ANALYZE",
        "pendingCount": 1,
        "taskStartedAt": null,
        "updatedAt": "2026-12-26T12:05:00Z",
        "lastSequence": 48,
        "stale": false
      },
      {
        "key": "workspace:1a2b3c40-7777-4888-8999-000011112222",
        "kind": "WORKSPACE",
        "projectId": "3d4e5f60-3333-4333-8444-555566667777",
        "workspaceId": "1a2b3c40-7777-4888-8999-000011112222",
        "conversationSessionId": null,
        "title": "测试git 以及 fork",
        "status": "RUNNING",
        "progressText": "任务运行中",
        "pendingCount": 0,
        "taskStartedAt": "2026-12-26T12:03:20Z",
        "updatedAt": "2026-12-26T12:04:58Z",
        "lastSequence": 120,
        "stale": false
      }
    ],
    "page": 0,
    "pageSize": 10,
    "hasNext": false,
    "recentItems": []
  }
}
```

