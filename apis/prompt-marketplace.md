# Prompt 与场景模板 REST API

## 1. 模块概览

| 项目 | 内容 |
| --- | --- |
| 基础 URL | `/api/v1` |
| 模块职责 | Prompt 在线编辑、版本审核发布、场景模板组合及新建项目选项查询 |
| 认证与隔离 | Bearer Access Token；资源按当前认证用户的 `platformId` 隔离 |
| 状态边界 | 只有 `APPROVED + PUBLIC + enabled` 的 Prompt/Skill 才能用于模板或 CUSTOM 项目 |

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
| `DELETE` | `/api/v1/prompts/{id}?lockVersion={lockVersion}` | 逻辑删除已停用且已下架 Prompt |

### 2.2 列表与选项

`GET /api/v1/prompts?reviewStatus=REVIEWED&keyword=架构&page=1&pageSize=20`

`reviewStatus` 可为 `PENDING` 或 `REVIEWED`（已审核，包含 `APPROVED` 与 `REJECTED`）；`pageSize` 范围为 1-100。列表响应为 `items/page/pageSize/total/totalPages` 分页结构。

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

### 2.4 审核、启停与发布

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

### 2.5 Prompt 错误码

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
| `GET` | `/api/v1/scenario-templates` | 查询平台模板及当前可用性 |
| `GET` | `/api/v1/scenario-templates/options` | 查询可供新建项目选择的模板 |
| `POST` | `/api/v1/scenario-templates` | 创建模板并固化 Prompt/Skill 版本 |
| `POST` | `/api/v1/scenario-templates/{id}/review` | 审核模板 |
| `POST` | `/api/v1/scenario-templates/{id}/enabled` | 启用或停用模板 |
| `POST` | `/api/v1/scenario-templates/{id}/publication` | 发布或下架模板 |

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

## 4. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/prompts' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"name":"架构设计","description":"架构方案产出","tags":["design"],"content":"你是一名资深架构师。"}'

curl --request GET 'http://localhost:8080/api/v1/scenario-templates/options' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
```

## 5. 项目引用边界

Prompt、Skill 和模板只在项目创建请求中被读取；项目创建事务会生成项目自己的快照。源资源后续编辑、发布、下架或删除不会影响既有项目；当前版本没有提供已有项目中途换绑接口。
