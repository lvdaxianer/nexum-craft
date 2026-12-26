# 会话模式 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 会话管理（`session-management`） |
| 文档路径 | `apis/session-management.md` |
| 模块职责 | 管理独立快速会话、临时工作区元数据、标签、归档和恢复；Runtime 聊天代理由后续会话桥接接口提供 |
| 基础 URL / 版本 | `/api/v1` |
| 认证与隔离 | 所有端点要求已认证 Bearer Access Token 和 `menu:sessions`；服务端按当前用户 `id` 和平台 `platformId` 做资源归属校验 |

### 1.1 Controller / route 覆盖表

| Controller | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `ConversationSessionController` | `POST /api/v1/sessions` | [创建快速会话](#31-创建快速会话) | 已覆盖 |
| `ConversationSessionController` | `GET /api/v1/sessions` | [查询会话列表](#32-查询会话列表) | 已覆盖 |
| `ConversationSessionController` | `GET /api/v1/sessions/{id}` | [查询会话详情](#33-查询会话详情) | 已覆盖 |
| `ConversationSessionController` | `PATCH /api/v1/sessions/{id}` | [手动重命名](#34-手动重命名) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/archive` | [归档和恢复](#35-归档和恢复) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/restore` | [归档和恢复](#35-归档和恢复) | 已覆盖 |
| `ConversationSessionController` | `DELETE /api/v1/sessions/{id}` | [永久删除已归档会话](#36-永久删除已归档会话) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/fork` | [Fork 会话](#37-fork-会话) | 已覆盖 |
| `ConversationSessionController` | `POST /api/v1/sessions/{id}/personal-skills/sync` | [同步个人 Skill](#38-同步个人-skill) | 已覆盖 |
| `SessionBindingController` | `POST /api/v1/workspaces/{workspaceId}/session/personal-skills/sync` | [同步工作区会话个人 Skill](#39-同步工作区会话个人-skill) | 已覆盖 |
| `ConversationTagController` | `GET/POST /api/v1/session-tags`、`PATCH/DELETE /api/v1/session-tags/{id}` | [标签管理](#4-标签管理与绑定) | 已覆盖 |
| `ConversationTagController` | `PUT/DELETE /api/v1/session-tags/sessions/{sessionId}/tags/{tagId}` | [给会话添加或移除标签](#43-给会话添加或移除标签) | 已覆盖 |
| `ConversationSessionNexumBridgeController` | `ANY /api/v1/sessions/{sessionId}/nexum/**` | [会话同源 Chat/SSE 代理](#310-会话同源-chatsse-代理) | 已覆盖 |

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

成功 `200`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "items": [],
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

路径参数 `{id}` 为会话 UUID。成功返回与创建接口相同的会话对象；资源不存在、跨用户或跨平台访问统一返回 `404 NOT_FOUND`，避免泄露资源存在性。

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

### 3.7 Fork 会话

`POST /api/v1/sessions/{id}/fork`

Fork 只允许活动会话。服务端复制临时工作区内容，调用 Runtime Fork 复制完整消息历史，再复制源会话标签；请求必须携带新的 `Idempotency-Key`。重复请求返回同一个 Fork 会话，相同幂等键指向不同源会话返回 `409 IDEMPOTENCY_CONFLICT`。

请求体为空；成功返回 `201`，响应对象中的 `forkedFromId` 指向源会话。工作区复制、Runtime Fork 或平台保存失败时，服务端清理目标副本并保留源会话不变。

### 3.8 同步个人 Skill

`POST /api/v1/sessions/{id}/personal-skills/sync`

将当前用户“我的 Skill”集合同步到指定的活动快速会话。服务端按用户和平台范围锁定会话，计算个人 Skill 集合指纹；若与会话最近一次成功同步的指纹一致，直接短路返回，不重复下载、物化或调用 Runtime。

指纹变化时，服务端先把个人 Skill 包物化到会话工作区的 `.nexum/skills/personal/<resource-id>/v<version>/`，再使用 Runtime 支持的 Session Skill 批量 `POST` 添加当前集合，并按会话保存的个人 Skill 名称快照发送 `DELETE` 停用已删除的个人 Skill，最后清理旧个人目录并保存新指纹和名称快照。项目模板目录（例如 `.nexum/skills/template`）不属于个人来源，永远不会被该接口清理。空集合会停用上一轮登记的个人 Skill。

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
    "changed": true
  }
}
```

`changed=false` 表示本次请求命中指纹短路；不是本人会话返回 `404 NOT_FOUND`，归档会话返回 `409 WORKSPACE_ARCHIVED`，工作区路径越界返回 `403 PATH_OUT_OF_BOUND`，个人 Skill 物化失败返回 `503 SKILL_PROVISION_FAILED`，Runtime 不可用返回 `503 DELIVERY_NEXUM_UNAVAILABLE`。上述失败不会保存新指纹，客户端可以安全重试。

### 3.9 同步工作区会话个人 Skill

#### 3.9.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 同步工作区会话个人 Skill |
| 接口用途 | 将当前用户“我的 Skill”集合注入项目工作区对应的 Runtime 会话 |
| 业务场景 | 工作区会话首次打开、刷新或同步失败后重试；聊天代理在同步成功前不开放 |
| 权限要求 | Bearer Access Token；当前用户必须拥有该工作区，且项目与工作区均未归档 |
| 幂等性 | 指纹幂等；相同个人 Skill 集合只返回 `changed=false`，不重复物化或替换 Runtime 来源 |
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
    "changed": true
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
    "changed": false
  }
}
```

### 3.10 会话同源 Chat/SSE 代理

`ANY /api/v1/sessions/{sessionId}/nexum/**`

浏览器只访问 Spring 同源路径；服务端校验当前用户归属、平台会话状态和 Runtime Session ID 白名单后，使用服务端 Runtime 凭据转发请求。`GET` 历史、状态和 SSE 事件会保留 `Last-Event-ID`，事件中的最大 `sequence` 会保存为会话 checkpoint。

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
