# Prompt 与场景模板 REST API

## 1. 模块概览

| 项目 | 内容 |
| --- | --- |
| 基础 URL | `/api/v1` |
| 模块职责 | Prompt 在线编辑、版本审核发布、场景模板组合及新建项目选项查询 |
| 认证与隔离 | Bearer Access Token + `menu:marketplace:prompt`；读接口还需要 `platform:skill:read`、`platform:skill:manage` 或 `platform:user:manage`，写接口还需要 `platform:skill:manage` 或 `platform:user:manage`；资源按当前认证用户的 `platformId` 隔离 |
| 状态边界 | 只有 `APPROVED + PUBLIC + enabled` 的 Prompt/Skill 才能用于模板或 CUSTOM 项目 |

### 1.1 Controller/route 覆盖

| Controller | 对外端点 | 文档范围 |
| --- | --- | --- |
| `PromptController` | `/api/v1/prompts` 及其子路由 | 第 2 节 |
| `ScenarioTemplateController` | `/api/v1/scenario-templates` 及其子路由 | 第 3 节 |

除统一响应契约外，所有 JSON 成功响应均使用 [`code/message/data` envelope](./response-contract.md)。错误响应包含 `errorCode`、`message`、`traceId` 和安全的 `details`。

## 2. Prompt 广场

### 2.1 路由覆盖

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/v1/prompts` | 分页查询 Prompt，支持审核状态和关键字 |
| `GET` | `/api/v1/prompts/options` | 查询当前平台可用于新建项目的 Prompt |
| `POST` | `/api/v1/prompts` | 创建待审核 Prompt，返回 `201` |
| `PUT` | `/api/v1/prompts/{id}` | 编辑并生成新的不可变版本 |
| `POST` | `/api/v1/prompts/{id}/review` | 审核当前版本 |
| `POST` | `/api/v1/prompts/{id}/enabled` | 启用或停用 |
| `POST` | `/api/v1/prompts/{id}/publication` | 发布或下架 |
| `GET` | `/api/v1/prompts/{id}/versions` | 分页查询 Prompt 版本历史摘要 |
| `GET` | `/api/v1/prompts/{id}/versions/{version}` | 查询单个 Prompt 版本只读详情 |
| `DELETE` | `/api/v1/prompts/{id}?lockVersion={lockVersion}` | 逻辑删除已停用且已下架 Prompt |

### 2.2 列表与选项

`GET /api/v1/prompts?reviewStatus=REVIEWED&keyword=架构&page=1&pageSize=20`

`reviewStatus` 可为 `PENDING` 或 `REVIEWED`（已审核，包含 `APPROVED` 与 `REJECTED`）；`pageSize` 范围为 1-100。列表响应为 `items/page/pageSize/total/totalPages` 分页结构。列表项是轻量卡片，包含名称、描述、标签、状态、当前版本和最多 240 字符的 `preview`，不返回完整 `content`；当前版本在服务端按当前页 Prompt ID 批量读取并内存组装，不会逐卡查询版本。

打开编辑抽屉后，客户端再按 Prompt ID/版本请求 `GET /api/v1/prompts/{id}/versions/{version}` 读取正文；正文加载失败只影响当前抽屉，可局部重试。版本历史仍由 `/versions` 和单版本详情独立加载。

`GET /api/v1/prompts/options` 只返回当前平台未删除、已审核、已启用、已公开的 Prompt，并包含当前版本的 `content`。该接口供新建项目能力选择器使用，不返回其它平台资源。

### 2.3 创建与编辑

请求体：

```json
{
  "name": "架构设计",
  "description": "架构方案产出",
  "tags": ["design"],
  "content": "你是一名资深架构师，请输出可验证的架构方案。"
}
```

`name` 最长 128 字符且平台内规范化后唯一；`description` 最长 500 字符；`content` 必填且最长 20000 字符；单个标签最长 64 字符。创建产生 `PENDING/OFFLINE/enabled=false` 的 v1。

编辑使用 `PUT /api/v1/prompts/{id}`，产生递增的新版本并重新进入 `PENDING/OFFLINE/enabled=false`；已写入项目或模板的 Prompt 正文快照不会被修改。

### 2.4 版本历史

`GET /api/v1/prompts/{id}/versions?page=1&pageSize=20` 按版本号倒序返回全部已生成版本的摘要。响应使用统一分页结构，单项包含 `id`、`promptId`、`version`、`createdAt` 和 `current`；`current=true` 仅表示该版本是 Prompt 当前版本。

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "items": [
      {
        "id": "018f0000-0000-7000-8000-000000000002",
        "promptId": "018f0000-0000-7000-8000-000000000001",
        "version": 2,
        "createdAt": "2026-12-11T02:35:00Z",
        "current": true
      }
    ],
    "page": 1,
    "pageSize": 20,
    "total": 2,
    "totalPages": 1
  }
}
```

`GET /api/v1/prompts/{id}/versions/{version}` 返回指定版本正文及同样的审计字段：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "id": "018f0000-0000-7000-8000-000000000002",
    "promptId": "018f0000-0000-7000-8000-000000000001",
    "version": 2,
    "content": "你是一名资深架构师，请输出可验证的架构方案。",
    "createdAt": "2026-12-11T02:35:00Z",
    "current": true
  }
}
```

两个版本查询接口均按当前认证用户的 `platformId` 校验资源，并排除逻辑删除 Prompt；资源或版本不存在、跨平台访问统一返回 `404 PROMPT_NOT_FOUND`。`page` 和 `pageSize` 必须为正数，`pageSize` 最大为 100。

#### 2.4.1 查询版本列表接口定义

| 项目 | 内容 |
| --- | --- |
| Method / URL | `GET /api/v1/prompts/{id}/versions` |
| 用途 | Prompt 广场打开版本历史时读取版本摘要 |
| Path 参数 | `id`：Prompt UUID，必填 |
| Query 参数 | `page`：正整数，默认 1；`pageSize`：1-100，默认 20 |
| Request Header | `Authorization: Bearer <ACCESS_TOKEN>`，必填；`Accept: application/json` |
| Request Body | 不适用 |
| Request Cookie | 不适用 |
| 幂等性 | 只读、幂等；不需要 `Idempotency-Key` |
| 时间格式 | `createdAt` 使用 ISO-8601 UTC |

成功返回 `200 OK`、`Content-Type: application/json` 和分页响应；空结果返回 `200` 且 `items=[]`。参数非法返回 `400 VALIDATION_ERROR`；未认证/无权限返回 `401/403`；资源不存在、跨平台或已删除返回 `404 PROMPT_NOT_FOUND`；服务端异常按统一错误 envelope 返回 `500 INTERNAL_ERROR`。

```bash
curl --request GET 'http://localhost:8080/api/v1/prompts/<PROMPT_ID>/versions?page=1&pageSize=20' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

#### 2.4.2 查询单个版本详情接口定义

| 项目 | 内容 |
| --- | --- |
| Method / URL | `GET /api/v1/prompts/{id}/versions/{version}` |
| 用途 | 用户点击版本列表项后读取该版本的只读正文 |
| Path 参数 | `id`：Prompt UUID，必填；`version`：大于等于 1 的整数，必填 |
| Query 参数 | 不适用 |
| Request Header | `Authorization: Bearer <ACCESS_TOKEN>`，必填；`Accept: application/json` |
| Request Body | 不适用 |
| Request Cookie | 不适用 |
| 幂等性 | 只读、幂等；不需要 `Idempotency-Key` |
| 时间格式 | `createdAt` 使用 ISO-8601 UTC |

成功返回 `200 OK`、`Content-Type: application/json` 和版本详情；版本不存在、资源跨平台或已删除返回 `404 PROMPT_NOT_FOUND`。详情查询不修改当前资源、版本或状态。

成功响应字段：`data.id`、`data.promptId` 为 UUID；`data.version` 为正整数；`data.content` 为只读正文字符串；`data.createdAt` 为 ISO-8601 UTC 时间；`data.current` 为当前版本布尔值。响应 Cookie：不适用。

```bash
curl --request GET 'http://localhost:8080/api/v1/prompts/<PROMPT_ID>/versions/2' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

典型错误响应（版本不存在、跨平台或资源已删除）：

```http
HTTP/1.1 404 Not Found
Content-Type: application/json

{"errorCode":"PROMPT_NOT_FOUND","message":"Prompt 资源不存在","details":[],"traceId":"trace_example_001"}
```

### 2.5 审核、启停与发布

审核请求：

```json
{"decision":"APPROVE","lockVersion":0,"comment":null}
```

`decision` 只能为 `APPROVE` 或 `REJECT`，请求携带资源 `lockVersion` 进行并发保护。发布与启停请求：

`comment` 为可选审核备注；驳回时可以不填写，系统仍会进入 `REJECTED + OFFLINE + disabled`。

```json
{"published":true,"lockVersion":1}
```

状态流转：

```text
创建/编辑 -> PENDING + OFFLINE + disabled
PENDING --审核通过--> APPROVED
APPROVED --启用--> enabled=true --发布--> PUBLIC
PENDING --驳回--> REJECTED + OFFLINE + disabled
PUBLIC --下架--> OFFLINE
```

删除请求：

```text
DELETE /api/v1/prompts/{id}?lockVersion=3
```

删除要求当前 `lockVersion` 匹配，且 Prompt 必须同时满足 `enabled=false`、`publicationStatus=OFFLINE`。删除为逻辑删除：资源从 Prompt 列表和选项接口隐藏，但不可变 Prompt 版本与已经写入项目的快照保留不变。成功返回 `204 No Content`；重复删除或资源不存在返回 `404 PROMPT_NOT_FOUND`，启用或已发布时返回 `409 PROMPT_INVALID_STATE`，版本过期返回 `409 CONFLICT`。

### 2.6 Prompt 错误码

| HTTP | `errorCode` | 场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 字段缺失、长度或格式不合法 |
| 400 | `PROMPT_INVALID_RESOURCE` | 引用的 Prompt 不满足资源门禁 |
| 401/403 | `UNAUTHORIZED` / `FORBIDDEN` | 未认证或缺少对应平台权限 |
| 404 | `PROMPT_NOT_FOUND` | 资源不存在或不属于当前平台 |
| 409 | `PROMPT_REVIEW_REQUIRED` | 未审核通过就启用或发布 |
| 409 | `PROMPT_INVALID_STATE` | 当前状态不允许该操作 |
| 409 | `CONFLICT` | 平台内名称冲突或并发版本过期 |

## 3. 场景模板

### 3.1 路由

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/v1/scenario-templates?page=1&pageSize=20` | 分页查询平台模板及当前可用性 |
| `GET` | `/api/v1/scenario-templates/options` | 查询可供新建项目选择的模板 |
| `GET` | `/api/v1/scenario-templates/{id}` | 查询模板详情 |
| `POST` | `/api/v1/scenario-templates` | 创建模板并固化 Prompt/Skill 版本 |
| `PUT` | `/api/v1/scenario-templates/{id}` | 更新模板草稿，不生成版本 |
| `POST` | `/api/v1/scenario-templates/{id}/review` | 审核模板 |
| `POST` | `/api/v1/scenario-templates/{id}/enabled` | 启用或停用模板 |
| `POST` | `/api/v1/scenario-templates/{id}/publication` | 发布或下架模板 |
| `DELETE` | `/api/v1/scenario-templates/{id}?lockVersion=...` | 逻辑删除模板 |
| `GET` | `/api/v1/scenario-templates/{id}/versions` | 分页查询版本历史 |
| `GET` | `/api/v1/scenario-templates/{id}/versions/{version}` | 查询版本只读详情 |

创建请求：

```json
{
  "name": "前端研发",
  "icon": "🧩",
  "description": "研发场景",
  "promptId": "<PROMPT_ID>",
  "skillIds": ["<SKILL_ID>"]
}
```

`promptId` 必填；`skillIds` 可为空，最多 20 个且不能重复。Prompt 与 Skill 必须在当前平台内处于 `APPROVED + PUBLIC + enabled`。创建时会保存 Prompt 正文、Prompt 版本与 Skill 版本/名称/Object Key 快照；选项响应对源资源实时检查并返回 `available/unavailableReason`。

管理列表使用 `page`（从 1 开始，默认 1）和 `pageSize`（默认 20，最大 100）分页，响应为统一 `PageResponse`，包含 `items`、`page`、`pageSize`、`total` 和 `totalPages`。列表项只返回卡片字段、`skillCount` 和可用性摘要，不返回 `promptSnapshot` 或完整 `skills` 快照。服务端按当前页模板 ID 批量读取模板 Skill 关系、Prompt、Prompt 版本和 Skill 元数据，再以内存 Map 组装；列表映射不读取对象存储。刷新或切换页码时，客户端应保留已有内容直到请求完成。

打开模板编辑抽屉后，客户端按 `GET /api/v1/scenario-templates/{id}` 惰性读取完整 Prompt/Skill 快照；对象存储存在性检查仅在详情或显式 options 读取边界执行。版本历史在打开版本抽屉后才请求 `/versions`，具体版本正文再按版本 ID 请求详情，失败均限制在当前抽屉并支持重试。

所有模板写接口都要求平台管理员权限（`platform:skill:manage` 或 `platform:user:manage`），并通过 `lockVersion` 做乐观锁校验；版本查询允许 `platform:skill:read`。请求 Cookie 不适用，认证只使用 `Authorization: Bearer <ACCESS_TOKEN>`，请求和响应媒体类型为 `application/json`。

### 3.2 更新模板草稿

`PUT /api/v1/scenario-templates/{id}` 只更新草稿和当前 Prompt/Skill 组合，不创建版本。更新后模板重新进入 `PENDING + OFFLINE + disabled`，必须重新审核、启用后才能发布。

```json
{
  "name": "前端研发二版",
  "icon": "🧩",
  "description": "研发场景二版",
  "promptId": "<PROMPT_ID>",
  "skillIds": ["<SKILL_ID>"],
  "lockVersion": 1
}
```

`name`、`promptId`、`lockVersion` 必填；`icon` 最长 32 个字符，`description` 最长 500 个字符，`skillIds` 可空且最多 20 个、不能重复。响应为 `ScenarioTemplateResponse`，其中 `publishedVersion` 保留原已发布版本指针，草稿保存不会改变它。

### 3.3 发布与版本规则

`POST /api/v1/scenario-templates/{id}/publication` 请求体为：

```json
{"published": true, "lockVersion": 2}
```

只有管理员确认 `published=true` 且模板为 `APPROVED + enabled` 时，服务才会在同一事务中创建下一连续版本，首个新模板版本为 `v1`。版本快照包含模板元数据、Prompt 正文与版本标识、Skill 名称/版本/Object Key/顺序及 SHA-256 `contentHash`。相同草稿摘要重复发布会复用当前版本，不创建重复版本；`published=false` 只执行下架，不创建版本、不改变当前版本号。发布成功响应中的 `data.publishedVersion` 是当前发布版本号。

### 3.4 版本历史列表

`GET /api/v1/scenario-templates/{id}/versions?page=1&pageSize=20` 返回按版本号倒序的 `PageResponse`。`page` 从 1 开始，默认 1；`pageSize` 默认 20，范围 1-100。版本列表只读，`current` 表示是否为模板当前发布版本。

成功响应示例：

```json
{
  "code": "OK",
  "message": "success",
  "data": {
    "items": [{
      "version": 2,
      "name": "前端研发",
      "promptVersion": 3,
      "skillCount": 1,
      "contentHash": "<SHA256>",
      "publishedBy": "admin",
      "publishedAt": "2026-12-11T10:00:00Z",
      "current": true
    }],
    "page": 1,
    "pageSize": 20,
    "total": 1,
    "totalPages": 1
  }
}
```

### 3.5 版本详情

`GET /api/v1/scenario-templates/{id}/versions/{version}` 返回指定版本完整只读快照。详情包含 `promptId`、`promptVersionId`、`promptContent`、`contentHash`、发布人/时间、当前标记和完整 `skills` 数组；没有任何更新或切换版本接口。

### 3.6 逻辑删除

`DELETE /api/v1/scenario-templates/{id}?lockVersion=2` 只允许已停用且已下架模板。成功返回 `204 No Content`；删除只隐藏模板，不删除版本记录和已创建项目的模板快照。删除后模板不会出现在管理列表或 `/options`。

### 3.7 通用响应与错误

成功 JSON 使用 `code/message/data` envelope；逻辑删除成功无响应体。常见错误如下：

| HTTP 状态 | `errorCode` | 触发条件 |
| --- | --- | --- |
| `400` | `VALIDATION_ERROR` / `TEMPLATE_INVALID_RESOURCE` | 参数缺失、范围非法或源 Prompt/Skill 不可用 |
| `401` | `UNAUTHORIZED` | 缺少或失效 Bearer Token |
| `403` | `FORBIDDEN` | 非平台管理员调用写接口 |
| `404` | `TEMPLATE_NOT_FOUND` | 模板或版本不属于当前平台、或已逻辑删除 |
| `409` | `CONFLICT` | `lockVersion` 过期、名称冲突或并发发布冲突 |
| `409` | `TEMPLATE_REVIEW_REQUIRED` / `TEMPLATE_INVALID_STATE` | 未审核、未启用或当前生命周期不允许操作 |

错误响应沿用统一结构，包含 `errorCode`、`message`、`traceId` 和安全的 `details`；调用方应根据 `traceId` 排查，修正锁版本或状态后重试，不应自动重复相同的删除请求。

## 4. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/prompts' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"name":"架构设计","description":"架构方案产出","tags":["design"],"content":"你是一名资深架构师。"}'

curl --request GET 'http://localhost:8080/api/v1/scenario-templates/options' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'

curl --request GET 'http://localhost:8080/api/v1/scenario-templates/<TEMPLATE_ID>/versions?page=1&pageSize=20' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'

curl --request GET 'http://localhost:8080/api/v1/scenario-templates/<TEMPLATE_ID>/versions/2' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
```

## 5. 项目引用边界

Prompt、Skill 和模板只在项目创建请求中被读取；项目创建事务会生成项目自己的快照。源资源后续编辑、发布、下架或删除不会影响既有项目；当前版本没有提供已有项目中途换绑接口。
