# 项目管理 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 项目管理（`project-management`） |
| 基础 URL / 版本 | `/api/v1` |
| 模块职责 | 创建、查询、编辑和删除平台项目，支持 CUSTOM 能力组合、双模型绑定及一个项目下多个 Git 仓库 |
| 认证与隔离 | Bearer Access Token + `menu:projects`；所有项目和模型绑定按 `nexum.platform-id` 隔离 |

### 1.1 Controller / route 覆盖表

| Controller | 对外端点 | 覆盖状态 |
| --- | --- | --- |
| `ProjectController` | `GET /api/v1/projects` | 已覆盖 |
| `ProjectController` | `GET /api/v1/projects/summary` | 项目进行中/已归档数量汇总 |
| `ProjectController` | `GET /api/v1/projects/options` | 项目筛选器轻量选项，仅返回 ID、名称和归档状态 |
| `ProjectController` | `GET /api/v1/projects/{id}` | 已覆盖 |
| `ProjectController` | `POST /api/v1/projects` | 已覆盖 |
| `ProjectController` | `POST /api/v1/projects/provision` | 一次性创建项目、工作区和会话，支持模板/CUSTOM 能力快照 |
| `ProjectController` | `GET /api/v1/projects/{id}/provisioning` | 查询最近一次初始化状态 |
| `ProjectController` | `POST /api/v1/projects/{id}/archive` | 已覆盖 |
| `ProjectController` | `POST /api/v1/projects/{id}/restore` | 已覆盖 |
| `ProjectController` | `PUT /api/v1/projects/{id}` | 已覆盖 |
| `ProjectController` | `PATCH /api/v1/projects/{id}/metadata` | 已覆盖 |
| `ProjectController` | `DELETE /api/v1/projects/{id}` | 已覆盖 |

除删除项目的 `204 No Content` 外，JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；本文成功响应示例展示 `data` 内层。

## 2. 双模型契约

创建和更新请求必须同时提供 `textModelId` 与 `multimodalModelId`。服务端逐个校验模型属于当前平台、处于启用状态且类型匹配；不会从平台默认值推导，也不会写入缺少模型绑定的项目。

请求字段：

```json
{
  "name": "订单服务重构",
  "description": "支付订单服务改造",
  "type": "git",
  "source": "https://git.example.com/group/orders.git",
  "repositories": [
    {
      "source": "https://git.example.com/group/orders-web.git",
      "purpose": "前端",
      "branch": "main"
    },
    {
      "source": "https://git.example.com/group/orders-api.git",
      "purpose": "后端",
      "branch": "develop"
    }
  ],
  "textModelId": 12,
  "multimodalModelId": 15
}
```

`type` 只能是 `git`、`folder`、`blank`；`name` 最长 128 字符；`description` 最长 500 字符；`source` 最长 512 字符。缺少任一模型 ID 返回 `400 VALIDATION_ERROR`；模型不存在或不属于当前平台返回 `404 NOT_FOUND`；模型停用或类型不匹配返回 `400 PROJECT_MODEL_INVALID`。
同一平台的项目名称不区分大小写且必须唯一；重复创建或改名冲突返回 `409 CONFLICT`。

`repositories` 仅适用于 `type=git`。每个元素的 `source` 必填且最长 512 个字符，`purpose` 和 `branch` 最长 128 个字符；`branch` 缺省为 `main`。服务端按数组顺序保存配置，并从仓库 URL 的最后一段推导只读目录名，例如 `orders-web.git` 对应 `git/orders-web/`。客户端不得提交目录名；目录名必须安全且在同一项目内唯一。

为了兼容旧客户端，`source` 仍表示首个仓库的来源，`branch` 仍表示首个仓库的分支。提交非空 `repositories` 时，服务端以数组为准并将首个元素同步到这两个兼容字段；未提交 `repositories` 时，`type=git` 仍按 `source` 创建一个仓库。`folder` 和 `blank` 项目不得提交仓库数组，否则返回 `400 PROJECT_REPOSITORY_INVALID`。

`repositories[]` 请求字段：

| 字段 | 类型 | 必填 | 默认值/范围 | 说明 |
| --- | --- | --- | --- | --- |
| `source` | string | 是 | 最长 512 个字符 | Git 远程仓库地址 |
| `purpose` | string/null | 否 | null；最长 128 个字符 | 仓库用途，例如前端、后端 |
| `branch` | string/null | 否 | `main`；最长 128 个字符 | 该仓库要使用的分支 |

`repositories[]` 响应字段在请求字段之上增加 `directoryName`、`status`、`errorCode`、`errorMessage` 和 `retryable`。`directoryName` 由服务端从来源推导；`status` 使用 `PENDING`、`PROCESSING`、`READY`、`FAILED`；客户端只对失败且可重试的元素展示重试入口。完整状态迁移和一次性会话上下文见 [会话来源准备契约](./session-source-preparation.md)。

## 3. 端点

### 3.1 查询项目列表

`GET /api/v1/projects`

查询参数：

| 参数 | 类型 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `page` | integer | `1` | 从 1 开始的页码 |
| `size` | integer | `10` | 每页条数，范围 `1..100` |
| `like` | string | 空 | 仅按项目名称执行不区分大小写的包含匹配 |
| `archived` | boolean | `false` | `false` 查询进行中项目，`true` 查询已归档项目 |

成功返回 `200` 和分页项目卡片数据。列表只返回卡片所需字段，不读取或返回模型、模板快照和仓库配置详情；项目工作区数量由服务端按当前页项目 ID 批量聚合后组装，成员数量保持现有稳定语义。模型摘要、模板摘要和仓库配置只在项目详情接口中返回。分页响应的 `data` 内层结构如下：

```json
{
  "items": [
    {
      "id": "01JPROJECT0000000000000001",
      "name": "订单服务重构",
      "description": "支付订单服务改造",
      "scenario": "delivery",
      "type": "git",
      "source": "https://git.example.com/group/orders.git",
      "workspaceCount": 2,
      "memberCount": 1,
      "updatedAt": "2026-12-28T06:51:28.511131Z",
      "archived": false
    }
  ],
  "page": 1,
  "pageSize": 10,
  "total": 1,
  "totalPages": 1
}
```

归档项目不会从 API 查询结果中删除，前端可据此切换进行中/已归档视图。请求未提供参数时，服务端默认返回进行中项目的第 1 页，每页最多 10 条。

列表服务端查询顺序为：分页读取当前可见范围内的项目、收集当前页项目 ID、一次性按项目 ID 聚合工作区数量、在内存中按项目 ID 组装卡片。列表请求不得逐项目读取模型、模板、仓库或工作区详情。

请求定义：

```http
GET http://localhost:8080/api/v1/projects?page=1&size=10&like=订单&archived=false
```

| 项目 | 内容 |
| --- | --- |
| `Authorization` | 必填，`Bearer <ACCESS_TOKEN>`；缺失或失效返回 `401 UNAUTHORIZED` |
| `Accept` | 可选，`application/json` |
| Cookie | 不适用；该读取接口不更新认证 Cookie |
| Request body | 不适用 |
| Response header | 成功和失败均返回 `X-Trace-Id`；响应体为 `application/json` |

常见错误：`400 VALIDATION_ERROR`（页码或页大小非法）、`401 UNAUTHORIZED`（未认证）、`403 FORBIDDEN`（无 `menu:projects` 权限）和 `500 INTERNAL_ERROR`（服务异常）。错误响应遵循统一错误契约并包含 `traceId`，不返回 SQL 或堆栈。

可运行请求示例：

```bash
curl --request GET 'http://localhost:8080/api/v1/projects?page=1&size=10&like=%E8%AE%A2%E5%8D%95&archived=false' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

### 3.2 查询项目轻量选项

`GET /api/v1/projects/options`

该接口只返回当前操作者可见且未逻辑删除的项目 `id`、`name` 和 `archived`，用于筛选器或其他下拉选项。它不返回项目描述、模型、模板快照、仓库和工作区详情，也不替代项目卡片分页接口。

成功响应：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": [
    {
      "id": "01JPROJECT0000000000000001",
      "name": "订单服务重构",
      "archived": false
    }
  ]
}
```

选项查询沿用 `menu:projects`、平台和项目所有者隔离规则；无可见项目时返回 `data: []`。客户端应在筛选器首次展开或明确需要时请求，选项请求失败不应阻塞 Token 统计等主体内容。

### 3.3 查询项目状态汇总

`GET /api/v1/projects/summary`

该接口独立返回当前用户可见范围内的进行中和已归档项目数量，排除已逻辑删除项目。它使用与项目列表相同的平台、管理员/所有者隔离规则，不受当前列表页码和名称关键字影响。

成功响应：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "activeCount": 4,
    "archivedCount": 2
  }
}
```

请求头：必须携带 `Authorization: Bearer <ACCESS_TOKEN>`；查询参数、请求体和 Cookie 不适用。未认证返回 `401 UNAUTHORIZED`，无项目菜单权限返回 `403 FORBIDDEN`，服务异常按统一错误契约返回 `traceId`。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `activeCount` | integer | 当前可见、未归档且未逻辑删除的项目数 |
| `archivedCount` | integer | 当前可见、已归档且未逻辑删除的项目数 |

请求定义：

```http
GET http://localhost:8080/api/v1/projects/summary
```

请求头：必须携带 `Authorization: Bearer <ACCESS_TOKEN>`；`Accept` 可选；查询参数、请求体和 Cookie 不适用。响应体为 `application/json`，成功和失败均返回 `X-Trace-Id`。未认证返回 `401 UNAUTHORIZED`，无项目菜单权限返回 `403 FORBIDDEN`，服务异常返回 `500 INTERNAL_ERROR` 并按统一错误契约返回 `traceId`。

可运行请求示例：

```bash
curl --request GET 'http://localhost:8080/api/v1/projects/summary' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

### 3.4 查询项目详情

`GET /api/v1/projects/{id}`

不存在或不属于当前平台返回 `404 NOT_FOUND`。归档项目仍可查询。

项目管理页的项目抽屉和项目详情页在打开/进入对应项目后，才调用此详情接口；项目列表页不会为了尚未打开的项目抽屉预取详情。

### 3.5 创建项目

`POST /api/v1/projects`

成功返回 `201`。项目写入和双模型校验在同一事务内执行。

### 3.5.1 一次性创建项目、工作区和会话

`POST /api/v1/projects/provision`

除项目基本字段外，请求必须携带 `idempotencyKey`、`textModelId` 和 `multimodalModelId`。`scenario` 可为 `qa`、`delivery` 或 `custom`；`type` 可为 `git`、`folder`、`blank`。`custom` 场景有两种互斥方式：不选择模板时 `promptId` 可省略，也可以提供已审核、已启用、已公开的 Prompt，`skillIds` 可为空或包含多个同样可用的 Skill；选择模板时必须同时提供已发布且当前可用的 `templateId` 与具体 `templateVersion`，模板自带 Prompt，此时不得再提供独立 `promptId` 或 `skillIds`：

```json
{
  "name": "订单服务重构",
  "description": "自定义交付能力组合",
  "scenario": "custom",
  "type": "git",
  "source": "https://git.example.com/group/orders-web.git",
  "branch": "main",
  "repositories": [
    {
      "source": "https://git.example.com/group/orders-web.git",
      "purpose": "前端",
      "branch": "main"
    },
    {
      "source": "https://git.example.com/group/orders-api.git",
      "purpose": "后端",
      "branch": "develop"
    }
  ],
  "textModelId": "<TEXT_MODEL_ID>",
  "multimodalModelId": "<MULTIMODAL_MODEL_ID>",
  "idempotencyKey": "project-create-20261211-001",
  "templateId": "<TEMPLATE_ID>",
  "templateVersion": 2
}
```

`branch` 仅对 `type=git` 的兼容单仓库请求生效；多仓库请求应在每个 `repositories[]` 元素中填写分支。项目创建完成后，AI 在会话中按数组顺序分别处理仓库：第一个仓库位于 `git/orders-web/`，第二个仓库位于 `git/orders-api/`，不会把多个仓库合并到同一个目录。每个仓库的准备状态独立记录；失败仓库可单独重试，已成功的仓库不会重复克隆。`folder` 和 `blank` 项目不使用 Git 仓库数组，并将工作区分支固定为 `无 Git 分支`。

服务端在创建事务内校验模板及指定发布版本，并从不可变版本快照读取 Prompt、Skill；随后将存在的 Prompt 正文、Prompt 版本以及 Skill 版本/对象 Key 深拷贝到 `project_template_snapshots` 与 `project_template_snapshot_skills`。自定义组合可以不生成项目能力快照；如果只选择 Skill，则只保存 Skill 快照。无项目 Prompt 的会话只使用平台内置工作区规则，不追加空 Prompt。会话初始化只读取项目快照；源模板或资源后续编辑、发布、下架、删除均不会改变已创建项目。重复 `idempotencyKey` 必须携带相同请求指纹；相同指纹返回原初始化结果，指纹不同返回 `409 IDEMPOTENCY_CONFLICT`。

响应 `201` 返回 `provisioningId`、`projectId`、`workspaceId`、`sessionId`、`status`、`checkpoint`、`sessionRoute`、`workspacePath`、`retryable` 和 `repositories`。`repositories[]` 按请求顺序返回 `source`、`purpose`、`branch`、服务端推导的 `directoryName`、`status`、`errorCode`、`errorMessage` 和 `retryable`。当前接口的初始化结果使用 `PENDING`、`PROCESSING`、`READY`、`FAILED` 语义；失败仓库的错误信息只在对应元素中返回。Skill 下发失败时返回可重试的 `FAILED` 初始化结果与 `SKILL_PROVISION_FAILED`，不会绑定半初始化会话。

多仓库成功响应的 `data` 内层示例：

```json
{
  "provisioningId": "01JPROVISION0000000000000001",
  "projectId": "01JPROJECT0000000000000001",
  "workspaceId": "01JWORKSPACE000000000000001",
  "sessionId": "session_001",
  "status": "READY",
  "checkpoint": "session_bound",
  "sessionRoute": "/projects/01JPROJECT0000000000000001/workspaces/01JWORKSPACE000000000000001/session",
  "workspacePath": "/data/nexum/projects/01JPROJECT0000000000000001/01JWORKSPACE000000000000001",
  "errorCode": null,
  "errorMessage": null,
  "retryable": false,
  "repositories": [
    {
      "source": "https://git.example.com/group/orders-web.git",
      "purpose": "前端",
      "branch": "main",
      "directoryName": "orders-web",
      "status": "READY",
      "errorCode": null,
      "errorMessage": null,
      "retryable": false
    },
    {
      "source": "https://git.example.com/group/orders-api.git",
      "purpose": "后端",
      "branch": "develop",
      "directoryName": "orders-api",
      "status": "FAILED",
      "errorCode": "SOURCE_PREPARATION_FAILED",
      "errorMessage": "仓库准备失败，可重试",
      "retryable": true
    }
  ]
}
```

`GET /api/v1/projects/{id}/provisioning` 返回相同的初始化结果结构，因此客户端可以读取 `repositories[]`，只重试 `status=FAILED` 且 `retryable=true` 的仓库；不要删除已经 `READY` 的仓库上下文。

`GET /api/v1/projects/{id}/provisioning` 返回该项目最近一次初始化结果，项目创建后的 Prompt/Skill 配置只读；本接口不支持已有项目中途换绑模板或资源。

### 3.6 编辑项目

`PUT /api/v1/projects/{id}`

请求体与创建相同，并支持按数组顺序替换当前项目的 Git 仓库配置。提交多仓库时服务端会原子校验所有来源和目录名；任一仓库非法或冲突时保留原项目，不留下半成品绑定。归档项目返回 `409 PROJECT_ARCHIVED`。

### 3.7 编辑项目名称和描述

#### 3.6.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 部分更新项目资料 |
| 接口用途 | 只修改项目名称和描述，避免资料编辑受无关项目配置字段影响 |
| 业务场景 | 项目设置页编辑器保存活动项目资料；服务端只更新名称和描述，保留来源、类型及模型绑定 |
| 权限要求 | 已认证用户；项目必须属于当前平台且未归档 |
| 幂等性 | 幂等；相同项目资料重复提交得到相同资源状态，不需要幂等键 |
| 版本 | `/api/v1` |

#### 3.6.2 请求定义

```http
PATCH http://localhost:8080/api/v1/projects/<PROJECT_ID>/metadata
```

| 项目 | 内容 |
| --- | --- |
| Method | `PATCH` |
| URL | `/api/v1/projects/{id}/metadata`；`id` 为项目 UUID |
| Content-Type | `application/json` |
| Accept | `application/json` |

##### Path parameters

| 参数名 | 类型 | 必填 | 格式/范围 | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `{id}` | string | 是 | UUID | `01JPROJECT000000000000000001` | 项目标识 |

##### Query、Form 和 Cookie

查询参数、表单参数和请求 Cookie：不适用。

##### Request headers

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <token>` | `Bearer <ACCESS_TOKEN>` | 身份认证 | 返回 `401 UNAUTHORIZED` |
| `Content-Type` | 是 | MIME type | `application/json` | 请求体编码 | 按 Spring 请求解析/校验规则返回 `400 VALIDATION_ERROR` |
| `Accept` | 否 | MIME type | `application/json` | 期望响应格式 | 不影响业务处理 |

##### requestBody

请求体为 JSON 对象，只允许承载资料字段；未知字段按现有 Jackson 配置处理。名称去除首尾空白后不能为空且最长 128 个字符；描述可为空且最长 500 个字符。

```json
{
  "name": "订单服务重构",
  "description": "支付订单服务改造"
}
```

| 字段路径 | 类型 | 必填 | 默认值 | 格式/范围 | 示例 | 业务说明 |
| --- | --- | --- | --- | --- | --- | --- |
| `name` | string | 是 | 无 | 去空白后 1-128 个字符；同一平台未删除项目中唯一 | `订单服务重构` | 新项目名称 |
| `description` | string/null | 否 | `""` | 最长 500 个字符 | `支付订单服务改造` | 新项目描述；缺省或 null 按空字符串保存 |

本请求不接收 `source`、`type`、`scenario`、`textModelId` 或 `multimodalModelId`；这些字段保持原值。

#### 3.6.3 响应定义

| HTTP 状态码 | 业务含义 | 触发条件 | 调用方处理 |
| --- | --- | --- | --- |
| `200 OK` | 更新成功 | 名称和描述通过校验且项目处于活动状态 | 使用响应 `data` 覆盖本地项目资料 |
| `400 Bad Request` | 参数错误 | 名称为空或字段超过长度限制 | 修正名称/描述后重试；保留用户草稿 |
| `401 Unauthorized` | 未认证 | Authorization 缺失或失效 | 重新认证 |
| `404 Not Found` | 项目不存在 | 项目不属于当前平台、已逻辑删除或不存在 | 刷新项目列表，不要重复提交 |
| `409 Conflict` | 业务状态冲突 | 名称重复，或项目已归档 | 修改名称或先恢复项目 |
| `500 Internal Server Error` | 服务端错误 | 服务内部异常 | 使用 trace ID 联系运维并按客户端策略重试 |

响应 Header：成功或失败均由服务端返回 `X-Trace-Id`；响应 Cookie：不适用。

成功响应的 `data` 是完整项目响应，至少包含 `id`、`name`、`description`、`source`、`repositories`、`textModel`、`multimodalModel` 和 `archived`。调用方必须以服务端返回值同步项目抽屉、详情缓存和列表。

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "id": "01JPROJECT000000000000000001",
    "name": "订单服务重构",
    "description": "支付订单服务改造",
    "source": "",
    "repositories": [],
    "archived": false
  }
}
```

错误响应遵循统一错误契约，包含稳定 `errorCode`、安全的 `message`、`traceId` 和 `details`；常见错误码为 `VALIDATION_ERROR`、`UNAUTHORIZED`、`NOT_FOUND`、`CONFLICT`、`PROJECT_ARCHIVED` 和 `INTERNAL_ERROR`。

#### 3.6.4 curl 示例

```bash
curl --request PATCH 'http://localhost:8080/api/v1/projects/<PROJECT_ID>/metadata' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"name":"订单服务重构","description":"支付订单服务改造"}'
```

#### 3.5.1 仓库维护后的 AI 同步语义

`PUT /api/v1/projects/{id}` 只更新项目配置和仓库上下文，不在请求事务内执行 Git Clone。项目创建或仓库配置变更成功后，项目详情中的仓库通常为 `PENDING`，由进入工作区会话后的 AI 在受控终端内执行 Clone/Checkout，并将每个仓库推进到 `PROCESSING`、`READY` 或 `FAILED`。已有工作区不会自动改动；客户端应在目标工作区显式发起一次性“让 AI 同步”任务。该任务只能使用相对目录 `git/<directoryName>/`，不得读取或输出 Git 凭据、绝对路径或其它工作区内容。

### 3.8 删除项目

`DELETE /api/v1/projects/{id}`

仅已归档且未逻辑删除的项目允许调用。成功返回 `204 No Content`，服务端只写入 `deleted=true`、删除时间和操作者，不物理删除项目、工作区、Token 统计或审计数据；历史工作区文件也不清理。不存在、不属于当前平台或已逻辑删除的项目返回 `404 NOT_FOUND`；未归档项目返回 `409 PROJECT_ARCHIVE_REQUIRED`。删除后项目不可恢复、不可进入，名称可被新的未删除项目复用。

请求头：必须携带 `Authorization: Bearer <ACCESS_TOKEN>`；请求体和 Cookie 不适用；幂等性为同一项目重复请求均按资源不可见返回 `404`，调用方应停止重试并通过归档管理刷新列表。

成功响应：无响应体，响应头包含 `X-Trace-Id`。

失败响应示例：

```json
{
  "errorCode": "PROJECT_ARCHIVE_REQUIRED",
  "message": "请先归档项目后再删除",
  "traceId": "trace_example_001",
  "details": {}
}
```

调用示例：

```bash
curl --request DELETE 'http://localhost:8080/api/v1/projects/<PROJECT_ID>' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

### 3.9 归档项目

`POST /api/v1/projects/{id}/archive`

成功返回 `200`，项目 `archived` 为 `true`，并在同一事务内将该项目下全部工作区标记为已归档。归档后的项目和工作区仍可查询，但不能编辑、创建、删除、执行任务或进入会话。

### 3.10 恢复项目

`POST /api/v1/projects/{id}/restore`

成功返回 `200`，仅将项目 `archived` 恢复为 `false`，不会自动恢复工作区。工作区仍保持已归档状态，必须通过工作区恢复接口逐个恢复。

### 3.11 归档/恢复工作区

`POST /api/v1/workspaces/{workspaceId}/archive`

归档单个工作区；父项目必须处于进行中状态。

`POST /api/v1/workspaces/{workspaceId}/restore`

恢复单个工作区；父项目必须已经恢复，否则返回 `409 PROJECT_ARCHIVED`：

```json
{
  "errorCode": "PROJECT_ARCHIVED",
  "message": "项目已归档，请先恢复项目"
}
```

两个接口均返回工作区对象，并包含 `archived` 字段。

## 4. 归档状态边界

- `GET /projects`、`GET /projects/{id}`、`GET /workspaces`、`GET /workspaces/{id}` 仍可查询归档资源。
- 归档项目的更新和删除返回 `PROJECT_ARCHIVED`。
- 归档工作区的进入、文件保存、终端执行、任务操作、快照创建/恢复、克隆和删除返回 `WORKSPACE_ARCHIVED`。
- 工作区接口会先校验父项目；父项目归档时返回 `PROJECT_ARCHIVED`。
- 项目永久删除不属于本次归档管理 UI 范围。

## 5. 成功响应

```json
{
  "id": 31,
  "name": "订单服务重构",
  "description": "支付订单服务改造",
  "type": "git",
  "source": "https://git.example.com/group/orders.git",
  "workspaceCount": 0,
  "memberCount": 1,
  "updatedAt": "2026-12-05T08:00:00Z",
  "archived": false,
  "textModel": {
    "id": 12,
    "name": "Nexum Code Pro",
    "model": "nexum-code-pro",
    "type": "text-generation",
    "enabled": true
  },
  "multimodalModel": {
    "id": 15,
    "name": "Vision Explore",
    "model": "vision-explore",
    "type": "multimodal",
    "enabled": true
  }
}
```

## 6. 错误响应

```json
{
  "errorCode": "PROJECT_MODEL_INVALID",
  "message": "项目模型绑定无效",
  "traceId": "trace_example_001",
  "details": {}
}
```

通用错误：`400 VALIDATION_ERROR`、`400 PROJECT_MODEL_INVALID`、`400 PROJECT_REPOSITORY_INVALID`、`400 GIT_CREDENTIAL_REQUIRED`、`400 GIT_AUTH_FAILED`、`400 GIT_HOST_UNTRUSTED`、`400 GIT_CLONE_FAILED`、`401 UNAUTHORIZED`、`404 NOT_FOUND`、`409 CONFLICT`、`409 PROJECT_REPOSITORY_CONFLICT`、`409 IDEMPOTENCY_CONFLICT`、`409 PROJECT_ARCHIVED`、`409 WORKSPACE_ARCHIVED`、`503 SKILL_PROVISION_FAILED`、`500 INTERNAL_ERROR`。错误响应不返回其它平台的模型名称、ID、凭据或命令输出；仓库校验错误可在 `details.field` 中指出 `repositories` 或具体元素字段。

## 7. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/projects' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"name":"订单服务重构","description":"支付订单服务改造","type":"git","source":"https://git.example.com/group/orders-web.git","repositories":[{"source":"https://git.example.com/group/orders-web.git","purpose":"前端","branch":"main"},{"source":"https://git.example.com/group/orders-api.git","purpose":"后端","branch":"develop"}],"textModelId":12,"multimodalModelId":15}'
```
