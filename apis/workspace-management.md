# 工作区管理 REST API

## 1. 资源边界

| 内容 | 契约 |
| --- | --- |
| 基础 URL | `/api/v1` |
| 认证 | Bearer Access Token + `menu:projects` |
| 数据隔离 | 所有工作区、任务和快照按 `nexum.platform-id` 隔离 |
| 项目边界 | 工作区必须绑定当前平台项目；跨平台或不存在项目返回 `404 NOT_FOUND` |
| 物理目录 | `${nexum.workspace-root}/{platformId}/projects/{projectId}/{workspaceId}` |
| 快照目录 | `${nexum.workspace-root}/{platformId}/snapshots/{workspaceId}/{snapshotId}` |

服务端只接受项目 ID、名称、分支和标签，项目名称、类型和物理路径从后端项目及工作区配置推导，不信任前端提交的路径。

除明确的 `204 No Content` 删除响应外，JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；本文工作区、Coding 和快照示例展示 `data` 内层。

### 1.1 Controller / route 覆盖表

| Controller | 对外端点 | 覆盖状态 |
| --- | --- | --- |
| `WorkspaceController` | `/api/v1/workspaces` 下的工作区、任务、资料上传、快照、版本、恢复和 Coding 路由 | 已覆盖；资料上传接受任意文件类型，Coding 支持元数据文件树、单文件正文惰性读取、写入和安全删除 |
| `SessionBindingController` | `GET /api/v1/workspaces/{workspaceId}/session`、`POST /api/v1/workspaces/{workspaceId}/session/archive`、`POST /api/v1/workspaces/{workspaceId}/session/restore` | 已覆盖；返回会话恢复信息及项目多仓库来源配置 |

终端仅保留受控命令执行；终端上传接口、按钮和拖拽入口已移除，文件资料统一使用 `materials` 接口写入 `references/raw/`。

## 2. 路由覆盖

| 方法 | 路由 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/workspaces?projectId={id}&page=1&pageSize=50` | 分页查询全部或指定项目的工作区卡片 |
| GET | `/api/v1/workspaces/{id}` | 查询工作区详情 |
| PATCH | `/api/v1/workspaces/{id}/name` | 修改工作区名称 |
| GET | `/api/v1/workspaces/{id}/branches` | Git 工作区查询远程分支 |
| POST | `/api/v1/workspaces` | 创建工作区并创建初始化任务 |
| POST | `/api/v1/workspaces/{id}/clone` | 按分支 Fork 工作区配置 |
| DELETE | `/api/v1/workspaces/{id}` | 删除工作区、任务、快照和目录 |
| POST | `/api/v1/workspaces/{workspaceId}/tasks/{taskId}/cancel` | 取消排队或执行中任务 |
| POST | `/api/v1/workspaces/{workspaceId}/tasks/{taskId}/retry` | 重试失败或已取消任务 |
| GET | `/api/v1/workspaces/{id}/snapshots` | 查询最近 100 条快照 |
| POST | `/api/v1/workspaces/{id}/snapshots` | 创建文件快照 |
| POST | `/api/v1/workspaces/{workspaceId}/snapshots/{snapshotId}/restore` | 恢复快照内容 |
| GET | `/api/v1/workspaces/{id}/sync-status` | 查询 references/artifacts 同步状态 |
| POST | `/api/v1/workspaces/{id}/sync-retry` | 重试指定 scope 的失败同步条目 |
| GET | `/api/v1/workspaces/{id}/materials` | 查询 `references/raw/` 下已经落盘的资料 |
| POST | `/api/v1/workspaces/{id}/materials` | 多文件上传到固定的 `references/raw/` 目录并登记同步 outbox |
| POST | `/api/v1/workspaces/{id}/versions` | 为 references/artifacts 生成 manual 版本 |
| GET | `/api/v1/workspaces/{id}/versions?scopeDir={scope}&page=0&size=20` | 查询 baseline/manual 版本列表 |
| GET | `/api/v1/workspaces/{workspaceId}/versions/{versionId}?page=0&size=50` | 查询版本元数据及分页 manifest |
| POST | `/api/v1/workspaces/{workspaceId}/versions/{versionId}/restore` | 原子恢复 baseline/manual 版本 |
| DELETE | `/api/v1/workspaces/{workspaceId}/versions/{versionId}` | 删除 manual 版本并释放其 manifest 引用 |
| GET | `/api/v1/workspaces/{workspaceId}/diff?scopeDir=references&from=v1&to=current&page=0&size=50` | 查询版本或当前工作副本的文件级差异 |
| GET | `/api/v1/workspaces/{workspaceId}/diff/file?scopeDir=references&from=v1&to=v2&path=需求.md` | 查询单文件内容差异 |
| POST | `/api/v1/workspaces/{workspaceId}/recover` | 从最近 checkpoint 原子恢复缺失或空工作区 |
| GET | `/api/v1/workspaces/{id}/coding` | 查询工作区真实文件树元数据和差异；文件正文按需读取 |
| GET | `/api/v1/workspaces/{id}/files/{fileId}` | 读取单个工作区文本文件正文 |
| PUT | `/api/v1/workspaces/{id}/files/{fileId}` | 保存工作区 root 内的文件 |
| DELETE | `/api/v1/workspaces/{id}/files/{fileId}` | 删除工作区 root 内的文件或递归删除目录 |
| POST | `/api/v1/workspaces/{id}/terminal/exec` | 在虚拟工作区根目录内执行白名单终端命令 |
| POST | `/api/v1/workspaces/{id}/terminal` | Coding 工作台兼容的受控终端命令接口 |
| GET | `/api/v1/workspaces/{workspaceId}/session` | 获取或创建工作区对应的会话绑定与仓库来源上下文 |
| POST | `/api/v1/workspaces/{workspaceId}/session/archive` | 归档会话绑定并返回只读恢复信息 |
| POST | `/api/v1/workspaces/{workspaceId}/session/restore` | 恢复已归档会话绑定并重新允许会话写入 |

项目抽屉和项目详情页使用 `projectId` 查询当前项目的工作区；项目列表页不会在弹框打开前查询全量工作区。工作区详情抽屉打开后调用 `/workspaces/{id}`，快照面板在目标工作区已确定后调用 `/workspaces/{id}/snapshots`。前端 Mock 与真实接口保持相同的请求路径和查询参数。

快照列表按 `id desc` 返回最近 100 条记录；该接口保持数组响应以兼容现有快照面板，不会把工作区的全部历史快照加载到内存。需要更早历史时应增加分页接口，而不是放宽当前列表上限。

### 2.1 分页查询工作区卡片

#### 2.1.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 分页查询工作区卡片 |
| 接口用途 | 返回当前用户可见工作区的列表展示字段；工作区路径和任务详情通过详情接口按需加载 |
| 业务场景 | 进入项目列表、项目详情或工作区筛选页时调用；只读取当前页，避免一次加载全部工作区 |
| 权限要求 | Bearer Access Token；需要 `menu:projects`，结果按当前平台及项目归属隔离 |
| 幂等性 | 只读幂等；不使用 `Idempotency-Key` |
| 版本 | `/api/v1` |

#### 2.1.2 请求定义

```http
GET /api/v1/workspaces?projectId=<PROJECT_ID>&page=1&pageSize=50
```

| 参数 | 位置 | 类型 | 必填 | 默认值 | 约束 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| `projectId` | query | UUID | 否 | 无 | 必须属于当前平台且当前用户可见 | 按项目筛选 |
| `page` | query | integer | 否 | `1` | `>=1` | 一开始计数的页码 |
| `pageSize` | query | integer | 否 | `50` | `1-100` | 每页数量，上限 100 |

请求 Header：`Authorization: Bearer <ACCESS_TOKEN>` 必填，`Accept: application/json` 可选，`Content-Type` 不适用。请求 Cookie：不适用。请求体：不适用。

分页按工作区 ID 倒序，排序稳定；`total` 是当前筛选条件下的总数，`totalPages` 在无数据时为 `0`。列表卡片响应不包含 `path`、`agentTask` 等详情字段；调用方需要展示详情时，使用卡片中的 `id` 请求 `GET /api/v1/workspaces/{id}`。

#### 2.1.3 成功响应

HTTP `200 OK`，`Content-Type: application/json`，响应 Cookie：不适用。

```json
{
  "code": "OK",
  "message": "success",
  "data": {
    "items": [
      {
        "id": "01JWORKSPACE000000000000001",
        "name": "主线开发",
        "projectId": "01JPROJECT000000000000001",
        "projectName": "订单服务重构",
        "type": "git",
        "branch": "develop",
        "status": "ready",
        "tags": ["主线"],
        "updatedAt": "2026-12-28T08:00:00Z",
        "archived": false
      }
    ],
    "page": 1,
    "pageSize": 50,
    "total": 1,
    "totalPages": 1
  }
}
```

| 字段路径 | 类型 | 必有/可选 | 说明 |
| --- | --- | --- | --- |
| `data.items` | array<object> | 必有 | 当前页工作区卡片 |
| `data.items[].id` | UUID | 必有 | 工作区标识，用于详情查询 |
| `data.items[].name` | string | 必有 | 工作区名称 |
| `data.items[].projectId` | UUID | 必有 | 所属项目标识 |
| `data.items[].projectName` | string | 必有 | 所属项目名称 |
| `data.items[].type` | string | 必有 | `git`、`folder` 或 `blank` |
| `data.items[].branch` | string | 必有 | 当前分支；非 Git 工作区为 `无 Git 分支` |
| `data.items[].status` | string | 必有 | 工作区状态 |
| `data.items[].tags` | array<string> | 必有 | 工作区标签 |
| `data.items[].updatedAt` | string | 必有 | ISO-8601 UTC 更新时间 |
| `data.items[].archived` | boolean | 必有 | 是否已归档 |
| `data.page` | integer | 必有 | 当前页码 |
| `data.pageSize` | integer | 必有 | 当前页大小 |
| `data.total` | integer | 必有 | 匹配总数 |
| `data.totalPages` | integer | 必有 | 总页数 |

#### 2.1.4 错误响应

| HTTP 状态码 | `errorCode` | 触发条件 | 调用方处理 |
| --- | --- | --- | --- |
| `400 Bad Request` | `VALIDATION_ERROR` | `page` 或 `pageSize` 超出约束 | 修正 query 参数后重试 |
| `401 Unauthorized` | `UNAUTHORIZED` | Access Token 缺失或失效 | 重新认证 |
| `403 Forbidden` | `FORBIDDEN` | 缺少项目菜单权限 | 不要重复请求相同参数 |
| `404 Not Found` | `NOT_FOUND` | `projectId` 不存在、跨平台或当前用户不可见 | 清理筛选条件或刷新项目权限 |
| `500 Internal Server Error` | `INTERNAL_ERROR` | 服务端查询失败 | 保留当前列表并提供重试 |

错误响应根结构为 `errorCode`、`message`、`traceId` 和可选 `details`，不返回数据库字段或堆栈信息。

#### 2.1.5 可运行示例

```bash
curl --request GET 'http://localhost:8080/api/v1/workspaces?projectId=<PROJECT_ID>&page=1&pageSize=50' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

### 2.2 会话绑定与多仓库来源上下文

`SessionBindingController` 使用相同的工作区认证和平台隔离边界：Bearer Access Token + `menu:projects`；不存在、跨平台或无权访问的工作区返回 `404 NOT_FOUND`。三个端点都没有查询参数、表单参数、请求体或幂等键；成功响应使用 `200 OK` 与统一 `code/message/data` envelope。

两端点共用的请求约束：

| 项目 | 内容 |
| --- | --- |
| Path parameter | `{workspaceId}`：必填 UUID，目标工作区标识 |
| Query parameter | 不适用 |
| Form parameter | 不适用 |
| Request body | 不适用；`POST` 归档动作不接受 JSON body |
| `Authorization` | 必填，`Bearer <ACCESS_TOKEN>`；缺失或失效返回 `401 UNAUTHORIZED` |
| `Accept` | 可选，`application/json` |
| Request Cookie | 不适用 |
| Idempotency | 不适用；读取按绑定状态幂等，归档重复调用保持归档结果 |

#### 获取或创建会话绑定

```http
GET /api/v1/workspaces/{workspaceId}/session
```

接口会返回平台侧保存的 Nexum 会话恢复信息，并在 `data.repositories` 返回该项目的 Git 仓库配置。`repositories` 按项目配置顺序返回，每项包含：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `source` | string | Git 远程来源 |
| `purpose` | string/null | 仓库用途，例如前端或后端 |
| `branch` | string | 仓库分支，缺省时为 `main` |
| `directoryName` | string | 服务端推导的安全目录名；工作区目标为 `git/<directoryName>/` |
| `status` | string | 来源准备状态字段；当前初始响应为 `PENDING`，运行时可更新为 `PROCESSING`、`READY` 或 `FAILED` |
| `errorCode` | string/null | 对应仓库失败原因；无失败时为 `null` |
| `errorMessage` | string/null | 面向调用方的安全失败信息 |
| `retryable` | boolean | 该仓库是否可以单独重试 |

响应 `data` 内层示例：

```json
{
  "projectId": "01JPROJECT0000000000000001",
  "workspaceId": "01JWORKSPACE000000000000001",
  "scenario": "delivery",
  "sessionId": "session_001",
  "textModelId": "01JMODEL000000000000000001",
  "multimodalModelId": "01JMODEL000000000000000002",
  "modelSnapshot": "snapshot_001",
  "lastEventSequence": 12,
  "status": "ACTIVE",
  "sessionRoute": "/projects/01JPROJECT0000000000000001/workspaces/01JWORKSPACE000000000000001/session",
  "repositories": [
    {
      "source": "https://git.example.com/group/orders-web.git",
      "purpose": "前端",
      "branch": "main",
      "directoryName": "orders-web",
      "status": "PENDING",
      "errorCode": null,
      "errorMessage": null,
      "retryable": true
    },
    {
      "source": "https://git.example.com/group/orders-api.git",
      "purpose": "后端",
      "branch": "develop",
      "directoryName": "orders-api",
      "status": "READY",
      "errorCode": null,
      "errorMessage": null,
      "retryable": false
    }
  ]
}
```

成功响应 Header：`Content-Type: application/json`，并由服务端返回 `X-Trace-Id`；响应 Cookie：不适用。调用方应使用服务端返回的 `status`、`sessionRoute` 和 `repositories` 覆盖本地会话缓存，不应仅根据 `message` 判断成功。

响应字段还包括：`projectId`、`workspaceId`、`scenario`、`sessionId`、`textModelId`、`multimodalModelId`、`modelSnapshot`、`lastEventSequence`、`status` 和 `sessionRoute`。其中 `repositories` 为空时仍返回 `[]`。

#### 归档会话绑定

```http
POST /api/v1/workspaces/{workspaceId}/session/archive
```

接口将会话绑定归档后返回相同的 `SessionBindingResponse` 结构，仍保留 `repositories`，供归档页展示历史来源和后续恢复时继续使用。归档状态下客户端不得发送会话写入操作；归档或恢复的 UI 行为见 [会话来源准备契约](./session-source-preparation.md)。

两个端点都返回以下通用错误：`401 UNAUTHORIZED`（缺少或失效 Access Token）、`404 NOT_FOUND`（工作区不存在、跨平台或当前用户无权访问）、`409 WORKSPACE_ARCHIVED`（工作区已归档且当前操作不允许）以及 `500 INTERNAL_ERROR`。错误响应根结构为 `errorCode`、`message`、`traceId`、`details`，不套入成功 envelope。

#### 恢复会话绑定

```http
POST /api/v1/workspaces/{workspaceId}/session/restore
```

该接口将归档的工作区会话绑定恢复为 `ACTIVE`，重复调用保持活动状态；工作区本身必须仍处于可访问状态，响应继续返回 `repositories`，供客户端重新建立会话桥接。

调用示例：

```bash
curl --request GET 'http://localhost:8080/api/v1/workspaces/<WORKSPACE_ID>/session' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'

curl --request POST 'http://localhost:8080/api/v1/workspaces/<WORKSPACE_ID>/session/archive' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'

curl --request POST 'http://localhost:8080/api/v1/workspaces/<WORKSPACE_ID>/session/restore' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

## 3. 创建请求

```json
{
  "projectId": 31,
  "name": "支付流程验证",
  "branch": "feat/payment-flow",
  "tags": ["探索", "前端"]
}
```

`projectId` 和 `name` 必填；同一平台同一项目下名称不区分大小写且唯一。Git 项目缺少分支时使用 `main`，非 Git 项目统一返回 `无 Git 分支`。

### 3.1 Git 分支查询

`GET /api/v1/workspaces/{id}/branches` 只适用于 Git 项目。服务端在当前工作区的 `git/` 目录内执行受控的 `git branch -r`，过滤 `origin/HEAD -> ...` 指针，并返回当前分支和远程分支列表：

```json
{
  "branches": ["origin/main", "origin/develop"],
  "currentBranch": "main",
  "available": true,
  "warning": null
}
```

如果 Git 目录尚未准备好、命令失败或没有远程分支，接口仍返回 `200`，`available=false`，并回退到工作区已保存的当前分支；客户端应展示警告和重试入口。普通文件夹和空白工作区调用此接口返回 `400 WORKSPACE_GIT_ONLY`。

### 3.2 Fork 请求

```json
{"name":"支付流程副本","branch":"origin/develop"}
```

`name` 必填；`branch` 仅对 Git 工作区生效，缺省时使用 `main`。如果源工作区的 Git 目录已经准备好，服务端会在已知分支中校验所选分支；如果目录尚未准备好，服务端仍创建独立工作区并将分支校验交给进入会话后的 AI。分支不可用时由会话反馈可重试的失败原因。非 Git 工作区忽略 `branch` 并始终保存 `无 Git 分支`。

Git Fork 只由程序复制 `references/`、`artifacts/` 和 `other/` 等平台资源，目标 `git/` 代码目录由进入会话后的 AI 通过受控工具执行 Clone 和分支切换；普通文件夹 Fork 继续由程序复制目录内容。两种 Fork 都创建独立工作区和初始化任务。源 Git 目录尚未准备好时，服务端仍允许创建 Fork，并把分支校验和 Clone 交给会话 AI。

成功返回 `201`，创建工作区目录并持久化一个 `queued` 初始化任务：

```json
{
  "id": 41,
  "name": "支付流程验证",
  "projectId": 31,
  "projectName": "订单服务重构",
  "type": "git",
  "branch": "feat/payment-flow",
  "path": "/data/nexum/test-platform/projects/31/41",
  "status": "ready",
  "tags": ["探索", "前端"],
  "updatedAt": "2026-12-05T08:00:00Z",
  "agentTask": {
    "id": 72,
    "title": "初始化工作区",
    "status": "queued",
    "progress": 0,
    "message": "等待工作区任务执行。",
    "canCancel": true
  }
}
```

### 3.3 修改工作区名称

#### 3.3.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 修改工作区名称 |
| 接口用途 | 只更新指定工作区的名称，不修改 Git 分支、文件和会话内容 |
| 业务场景 | 用户在工作区标签右键菜单选择“重命名”后提交；工作区必须属于当前平台且未归档 |
| 权限要求 | Bearer Access Token；工作区及所属项目必须属于当前平台且处于活动状态 |
| 幂等性 | 幂等；相同工作区重复提交相同名称不会产生额外资源；不使用 `Idempotency-Key` |
| 版本 | `/api/v1` |

#### 3.3.2 请求定义

```http
PATCH /api/v1/workspaces/{id}/name
```

| 项目 | 内容 |
| --- | --- |
| Method | `PATCH` |
| URL | `/api/v1/workspaces/{id}/name`；`id` 为工作区 UUID |
| Content-Type | `application/json` |
| Accept | `application/json` |

##### Path parameters

| 参数名 | 类型 | 必填 | 格式/范围 | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | string | 是 | UUID | `01a2736c-c0d5-7000-bd8f-cf052fdd28f2` | 目标工作区标识 |

##### Query parameters

不适用。

##### Request headers

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <token>` | `Bearer <ACCESS_TOKEN>` | 身份认证 | 返回 `401 UNAUTHORIZED` |
| `Content-Type` | 是 | MIME type | `application/json` | 请求体编码 | 按 Spring 请求处理返回 `400` 或 `415` |
| `Accept` | 否 | MIME type | `application/json` | 期望 JSON 响应 | 不适用时按客户端默认处理 |

##### Request cookies

请求 Cookie：不适用。认证使用 `Authorization` 请求头。

##### requestBody

请求体必须是 JSON 对象，`name` 必填，去除首尾空白后不能为空，最长 128 个字符；服务端按同一平台、同一项目和名称不区分大小写检查唯一性，未知字段不参与更新。

```json
{
  "name": "支付流程验证-开发"
}
```

| 字段路径 | 类型 | 必填 | 默认值 | 格式/范围/枚举 | 示例 | 业务说明 |
| --- | --- | --- | --- | --- | --- | --- |
| `name` | string | 是 | 无 | 去除首尾空白后非空，最长 128 字符；同项目内不区分大小写唯一 | `支付流程验证-开发` | 工作区新名称 |

#### 3.3.3 响应定义

##### Response overview

| HTTP 状态码 | 业务含义 | 触发条件 | 调用方处理 |
| --- | --- | --- | --- |
| `200 OK` | 修改成功 | 名称合法且工作区可访问 | 使用 `data` 中的完整工作区资源更新本地状态 |
| `400 Bad Request` | 参数错误 | 名称为空、超长或 JSON 无效 | 修正名称后重试 |
| `401 Unauthorized` | 未认证 | Access Token 缺失或失效 | 重新认证 |
| `404 Not Found` | 资源不存在 | 工作区或所属项目不属于当前平台 | 不要依据响应推断跨平台资源存在 |
| `409 Conflict` | 名称冲突或状态冲突 | 同一项目已有相同名称，或工作区/项目已归档 | 修改为其它名称，或先恢复资源 |
| `500 Internal Server Error` | 服务端错误 | 未预期的持久化或内部异常 | 使用响应中的 trace ID 排障，按客户端重试策略处理 |

##### Response headers

| Header | 出现条件 | 示例 | 用途 |
| --- | --- | --- | --- |
| `Content-Type` | JSON 响应 | `application/json` | 响应媒体类型 |
| `X-Trace-Id` | 所有响应 | `trace_example_001` | 请求排障关联 ID |

##### Response cookies

响应 Cookie：不适用。

##### Success response

外层响应遵循 [`code/message/data envelope`](./response-contract.md)，`data` 返回完整工作区对象：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "id": "01a2736c-c0d5-7000-bd8f-cf052fdd28f2",
    "name": "支付流程验证-开发",
    "projectId": "01a2736c-c04a-7000-98f8-c2006d00a7cc",
    "projectName": "订单服务重构",
    "type": "git",
    "branch": "develop",
    "path": "/data/nexum/test-platform/projects/01a2736c/01a2736c",
    "status": "ready",
    "tags": ["开发"],
    "updatedAt": "2026-12-14T08:00:00Z",
    "agentTask": null,
    "archived": false
  }
}
```

| 字段路径 | 类型 | 必有/可选 | nullable | 示例 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `code` | string | 必有 | 否 | `OK` | 业务结果码 |
| `message` | string | 必有 | 否 | `操作成功` | 面向调用方的消息 |
| `data.id` | string | 必有 | 否 | UUID | 工作区标识 |
| `data.name` | string | 必有 | 否 | `支付流程验证-开发` | 服务端保存的新名称 |
| `data.projectId` | string | 必有 | 否 | UUID | 所属项目标识 |
| `data.projectName` | string | 必有 | 否 | `订单服务重构` | 所属项目名称 |
| `data.type` | string | 必有 | 否 | `git` | 工作区类型 |
| `data.branch` | string | 必有 | 否 | `develop` | 当前分支摘要 |
| `data.path` | string | 必有 | 否 | `/data/...` | 服务端工作区路径 |
| `data.status` | string | 必有 | 否 | `ready` | 工作区状态 |
| `data.tags` | array<string> | 必有 | 否 | `["开发"]` | 工作区标签 |
| `data.updatedAt` | string | 必有 | 否 | ISO 8601 | 最后更新时间 |
| `data.agentTask` | object/null | 必有 | 是 | `null` | 初始化任务摘要 |
| `data.archived` | boolean | 必有 | 否 | `false` | 是否已归档 |

##### Error response

```json
{
  "errorCode": "CONFLICT",
  "message": "请求冲突",
  "traceId": "trace_example_002",
  "details": {"field": "name"}
}
```

| 字段路径 | 类型 | 必有/可选 | 示例 | 说明 |
| --- | --- | --- | --- | --- |
| `errorCode` | string | 必有 | `CONFLICT` | 稳定机器可读错误码 |
| `message` | string | 必有 | `请求冲突` | 安全且可读的错误消息 |
| `traceId` | string | 必有 | `trace_example_002` | 排障关联 ID |
| `details` | object | 按实现 | `{ "field": "name" }` | 仅包含安全的结构化错误详情 |

#### 3.3.4 Complete example

```bash
curl --request PATCH 'http://localhost:8080/api/v1/workspaces/<WORKSPACE_ID>/name' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"name":"支付流程验证-开发"}'
```

客户端收到 `200` 后应按 `data.id` 合并 `data.name`，不要刷新整个工作区列表；收到 `400` 或 `409` 时保留输入并提示用户修正名称。

## 4. 任务与快照状态

任务允许的状态转换：`queued/processing -> cancelled`，`failed/cancelled -> queued`。非法操作返回 `409 WORKSPACE_TASK_INVALID`，并发版本冲突返回 `409 CONFLICT`。

快照创建会复制工作区当前目录内容并写入快照元数据；恢复会先清理工作区目录，再复制快照内容。工作区删除同时删除其快照目录。

## 5. 原始资料上传

工作区资料接口供项目用户读取或上传任意类型的工作区资料。资料固定存放在当前工作区的 `references/raw/`，不接受客户端目录参数；服务端不限制扩展名或 MIME 类型，只使用 multipart 文件名的单层文件名，拒绝绝对路径、包含 `/` 或 `\\` 的路径、`.`、`..`、控制字符和超过 128 个字符的名称。

### 5.1 刷新后读取

`GET /api/v1/workspaces/{id}/materials` 返回当前 `references/raw/` 下已经真实落盘的普通文件，前端工作区抽屉在首次打开、重新打开或刷新后调用该接口恢复资料列表。接口不返回临时文件、符号链接或服务器物理路径；结果按文件名稳定排序。清单受 `nexum.workspace.version.max-raw-material-files`（默认 20,000）限制，超过上限返回 `409 WORKSPACE_MATERIAL_LIST_LIMIT`，不会返回部分清单。

HTTP 状态为 `200 OK`，响应示例：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": [
    { "filename": "需求.md", "path": "references/raw/需求.md", "size": 1024 }
  ]
}
```

### 5.2 上传请求

请求要求 Bearer Access Token 和 `menu:projects`，工作区及所属项目必须属于当前平台且处于活动状态。单次最多 20 个文件，单文件大小不得超过 `nexum.workspace.version.max-blob-size`（默认 200 MiB）；空文件、无文件和超过数量上限返回 `400 VALIDATION_ERROR`。请求 Cookie 不适用，`Idempotency-Key` 不适用；同名资料不会覆盖已有文件，而是在该文件的结果中返回 `FAILED/CONFLICT`。

```http
POST /api/v1/workspaces/{id}/materials
Content-Type: multipart/form-data
```

| 参数 | 位置 | 类型 | 必填 | 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | path | UUID | 是 | 当前用户可访问的活动工作区 | 目标工作区标识 |
| `files` | multipart form-data | file[] | 是 | 1–20 个；每个文件不能为空且不超过配置大小 | 可重复出现的文件字段 |

请求 Header：`Authorization: Bearer <ACCESS_TOKEN>` 必填；`Content-Type: multipart/form-data` 必填；`Accept: application/json` 可选。请求体不使用 JSON，Query 参数、普通 form 参数和 Cookie 均不适用。

服务端先把每个文件写入同一目录下的临时文件，再使用同一文件系统的原子移动提交；只有原子移动成功且 outbox 条目成功登记后，单文件才返回 `UPLOADED`。同名冲突、路径越界、校验失败和单文件同步失败不会阻止同批其它文件继续处理。同步 worker 后续会把 `references` scope 的条目上传到 blob 存储并生成 checkpoint；失败条目可通过现有 `sync-status`/`sync-retry` 观察和重试。

### 5.3 成功响应

HTTP 状态为 `200 OK`，成功 envelope 的 `data.files` 按上传顺序返回每个文件结果：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "uploadedCount": 1,
    "failedCount": 1,
    "files": [
      {
        "filename": "需求.md",
        "path": "references/raw/需求.md",
        "size": 1024,
        "status": "UPLOADED",
        "errorCode": null,
        "message": null,
        "retryable": false
      },
      {
        "filename": "需求.md",
        "path": null,
        "size": 512,
        "status": "FAILED",
        "errorCode": "CONFLICT",
        "message": "请求冲突",
        "retryable": false
      }
    ]
  }
}
```

| 字段 | 类型 | nullable | 说明 |
| --- | --- | --- | --- |
| `data.uploadedCount` | integer | 否 | 已原子落盘并登记 outbox 的文件数 |
| `data.failedCount` | integer | 否 | 未完成的文件数 |
| `data.files[].filename` | string | 否 | 客户端文件名；失败时仍用于定位结果 |
| `data.files[].path` | string | 是 | 成功时固定为 `references/raw/<filename>`，失败为 `null` |
| `data.files[].size` | integer | 否 | 文件字节数 |
| `data.files[].status` | enum | 否 | `UPLOADED` 或 `FAILED` |
| `data.files[].errorCode` | string | 是 | 失败时的稳定错误码 |
| `data.files[].message` | string | 是 | 失败时的安全中文提示 |
| `data.files[].retryable` | boolean | 否 | 是否可重新上传该文件 |

### 5.4 错误与调用示例

整体请求错误包括：`401 UNAUTHORIZED`（缺少或失效 Token）、`404 NOT_FOUND`（工作区不存在或当前用户无权访问）、`409 WORKSPACE_ARCHIVED`（工作区或项目已归档）、`400 VALIDATION_ERROR`（没有文件、超过数量、空文件或超过大小），以及 `500 INTERNAL_ERROR`（工作区目录无法访问）。单文件冲突、路径越界和同步失败只写入 `data.files[]`，不会把整个批次转换为 HTTP 错误；文件失败时分别使用 `CONFLICT`、`PATH_OUT_OF_BOUND` 或 `INTERNAL_ERROR`。

```bash
curl --request POST 'http://localhost:8080/api/v1/workspaces/<WORKSPACE_ID>/materials' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json' \
  --form 'files=@./需求.md' \
  --form 'files=@./接口.csv'
```

成功或错误响应均返回 `X-Trace-Id`；错误根结构为 `errorCode`、`message`、`traceId`、`details`，不返回服务器物理路径或异常堆栈。

## 6. 异步同步状态

`GET /api/v1/workspaces/{id}/sync-status` 返回两个受管 scope 的状态，响应仍使用 `code/message/data` envelope：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": [
    {
      "scopeDir": "references",
      "state": "synced",
      "pendingCount": 0,
      "lastSyncedAt": "2026-12-06T08:00:00Z",
      "failedCount": 0
    },
    {
      "scopeDir": "artifacts",
      "state": "failed",
      "pendingCount": 1,
      "lastSyncedAt": "2026-12-06T07:59:00Z",
      "failedCount": 1
    }
  ]
}
```

`state` 只有 `synced`、`syncing`、`failed` 三种值；只要 scope 存在失败 entry，`failed` 就常驻，直到重试成功。`pendingCount` 包含 `pending` 和 `uploading` 条目；`lastSyncedAt` 为该 scope 最近一个 `done` 条目的更新时间。

`POST /api/v1/workspaces/{id}/sync-retry` 请求体：

```json
{"scopeDir":"references"}
```

接口只重试该 scope 的 `failed` entries，返回 `retriedCount` 和重试后的状态。`scopeDir` 只能是 `references` 或 `artifacts`；`git` 不进入版本同步体系。工作区 ID 按当前 `nexum.platform-id` 查询，跨平台或不存在的工作区统一返回 `404 NOT_FOUND`，响应不会暴露物理路径。

## 7. 版本生命周期

版本能力只覆盖 `references` 与 `artifacts`，`git` 目录不会进入 manifest、版本计数或 blob 存储。每个 scope 首次纳入版本体系时自动创建永久保留的 `baseline` v1；用户生成的版本为 `manual`，按版本号倒序返回，checkpoint 只作为异步恢复点，不出现在这里。

生成版本请求：

```json
{"scopeDir":"references","label":"支付流程初版"}
```

成功返回 `201` 及版本摘要；当前内容与最近版本一致时返回 `409 NO_CHANGES`。摘要包含 `versionNo`、`kind`、`fileCount`、`totalBytes`、`manifestHash`、`createdBy` 和 `createdAt`。版本列表使用 `page`/`size` 分页并在数据源阶段按 `versionNo desc` 读取当前页，不能依赖全量版本列表的内存切片；创建版本、建立基线和容量轮转所需的内部版本集合查询与页面列表查询分开。版本详情的 `files` 使用 `page`/`size` 分页，条目只暴露相对路径、blob hash、文件大小和 `blobIndexed` 元数据，不返回物理目录；服务先分页读取 manifest，再按当前页 hash 批量读取 blob 索引，空页不执行 blob 查询。

版本数量由 `nexum.workspace.version.max-count` 控制，默认值为 5，统计范围为 baseline+manual。默认 `nexum.workspace.version.on-limit=manual`：达到上限时返回 `409 VERSION_LIMIT_REACHED`，错误详情包含现有版本号，客户端选择一个 manual 调用删除接口后再生成。配置为 `auto-rotate` 时，服务端自动淘汰最旧的 manual；baseline 永远不能淘汰。

删除只接受当前平台和工作区内的 manual 版本，成功返回 `204`：

```bash
curl --request DELETE \
  'http://localhost:8080/api/v1/workspaces/<WORKSPACE_ID>/versions/<VERSION_ID>' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
```

删除会减少 manifest 对 blob 的引用，后续由 blob GC 回收不再引用且超过宽限期的对象。删除 baseline 或 checkpoint 返回 `400 BASELINE_IMMUTABLE`，跨平台/不存在的版本统一返回 `404 NOT_FOUND`。

恢复版本请求体可省略，默认先为当前相对最近版本存在变化的工作副本生成 manual 安全版本：

```json
{"snapshotCurrent":true}
```

恢复只替换目标版本所属的 `references` 或 `artifacts` scope，不触碰 `git`。服务端先从 blob 校验并写入临时目录，全部文件成功后再切换目录；任一 blob 不可用时原目录保持不变。成功响应包含 `overwrittenFileCount`、`overwrittenBytes`、可选的 `snapshotVersionId`、已入队变更数和 `checkpointScheduled`。恢复后的 checkpoint 由同步 worker 异步生成，期间可通过 sync-status 观察。

## 8. 版本差异

差异接口只接受同一工作区、同一受管目录内的 `current` 或 `vN` 引用；版本按用户可见的 baseline/manual 版本号解析，内部 checkpoint 不可作为比较端点。工作副本侧实时构建临时 manifest，不创建版本记录，也不读取 `git` 目录。

文件级清单接口：

```text
GET /api/v1/workspaces/{workspaceId}/diff
    ?scopeDir=references&from=v1&to=current&page=0&size=50
```

返回 `added`、`modified`、`deleted` 文件及 `sizeFrom`、`sizeTo`。列表只返回文件摘要，并以 `contentDeferred=true` 标识内容尚未读取；不会为每个文件打开 blob 或读取工作区正文。结果按虚拟路径排序并分页，服务只组装当前页摘要；两侧 manifest 均受 `nexum.workspace.version.max-manifest-files`（默认 20,000）限制，超过边界返回 `409 WORKSPACE_DIFF_LIMIT`。`size` 范围为 1–200。

单文件接口：

```text
GET /api/v1/workspaces/{workspaceId}/diff/file
    ?scopeDir=references&from=v1&to=v2&path=需求.md
```

只有该请求会读取两侧文件正文。成功响应包含 `fromContent`、`toContent`、`binary`、`truncated`、大小和行数统计。二进制、超大文件或不存在于两侧的路径不会泄露物理目录；跨平台工作区、无效版本引用、绝对路径和 `..` 路径统一返回安全错误。

## 9. 灾备恢复

`POST /api/v1/workspaces/{workspaceId}/recover` 只在工作区物理目录缺失或为空时执行恢复；已有内容时返回 `status=not_required`，不会覆盖工作副本。服务端按 `references`、`artifacts` 各自最新的内部 checkpoint 读取 manifest，先在临时目录下载并校验全部 blob 的大小与 SHA-256，再原子切换整个工作区目录。

成功响应：

```json
{
  "workspaceId": "<WORKSPACE_ID>",
  "status": "recovered",
  "workspaceStatus": "ready",
  "restoredScopeCount": 2,
  "restoredFileCount": 18,
  "restoredBytes": 1048576,
  "retryable": false,
  "recoveredAt": "2026-12-06T08:00:00Z"
}
```

恢复期间工作区状态为 `recovering`。任一 blob 不可读、摘要不匹配或原子切换失败时，原目录保持不变，接口返回 `503 WORKSPACE_RECOVERY_FAILED`，错误详情标明 `retryable=true`；再次调用同一接口即可重试。恢复成功后状态回到 `ready`，该流程不改变现有 WorkspaceSnapshot 的创建与恢复语义。

## 10. 错误契约

| HTTP | errorCode | 场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 缺少项目、名称或字段超限 |
| 400 | `WORKSPACE_GIT_ONLY` | 分支查询仅适用于 Git 工作区 |
| 400 | `WORKSPACE_BRANCH_INVALID` | Git Fork 分支不在当前工作区可用分支中 |
| 404 | `NOT_FOUND` | 工作区、项目、任务或快照不存在/不属于当前平台 |
| 409 | `CONFLICT` | 同项目工作区名称冲突、路径边界或乐观锁冲突 |
| 409 | `WORKSPACE_TASK_INVALID` | 任务当前状态不允许取消/重试 |
| 409 | `NO_CHANGES` | 当前工作副本与最近版本内容一致 |
| 409 | `VERSION_LIMIT_REACHED` | baseline+manual 达到版本数量上限 |
| 409 | `WORKSPACE_DIFF_LIMIT` | diff 两侧文件数量超过受控 manifest 上限 |
| 409 | `WORKSPACE_MATERIAL_LIST_LIMIT` | `references/raw/` 文件数量超过资料清单上限 |
| 400 | `BASELINE_IMMUTABLE` | baseline 或内部 checkpoint 不允许删除 |
| 400 | `VALIDATION_ERROR` | `sync-retry` 的 `scopeDir` 不是 `references` 或 `artifacts` |
| 503 | `WORKSPACE_RECOVERY_FAILED` | checkpoint 内容不可用或恢复切换失败，可重试 |
| 401 | `UNAUTHORIZED` | 缺少或失效 Access Token |
| 500 | `INTERNAL_ERROR` | 目录创建、复制、恢复等服务端 IO 失败 |

## 11. Coding 工作台

### 11.1 查询文件和输出

`GET /api/v1/workspaces/{id}/coding` 读取整个工作区 root 下的真实文件树元数据。响应中的 `files[].path` 始终是相对 workspace root 的路径；普通 `git/` 目录及其子目录正常返回，任意隐藏仓库控制目录 `.git/` 及其内容不返回；没有文件时返回空数组，`terminalLines` 和 `diffLines` 也返回空数组。为避免把整个工作区的正文一次性加载到内存，普通文本文件的 `content` 为 `null`；客户端选中文件后调用单文件接口。

```json
{
  "files": [
    {
      "id": "c3JjL0FwcC52dWU",
      "name": "App.vue",
      "path": "src/App.vue",
      "kind": "file",
      "language": "vue",
      "content": null,
      "saveStatus": "saved",
      "binary": false
    }
  ],
  "terminalLines": [],
  "diffLines": []
}
```

### 11.2 按需读取单个文件正文

```http
GET /api/v1/workspaces/{id}/files/{fileId}
```

`id` 是当前用户可访问的工作区 UUID，`fileId` 必须是文件树接口返回的 URL-safe Base64 相对路径标识。请求不使用 Query 参数、请求体或 Cookie，只需要 `Authorization: Bearer <ACCESS_TOKEN>` 和可选的 `Accept: application/json`。

接口只读取目标单个文件并返回完整 UTF-8 正文，目录、二进制文件、超过 1 MB 的文件、符号链接、隐藏 `.git/` 路径、越界路径和不存在目标返回 `400 VALIDATION_ERROR`；跨平台或无权工作区返回 `404 NOT_FOUND`。响应结构与文件树节点一致，但 `content` 只在本接口返回：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "id": "c3JjL0FwcC52dWU",
    "name": "App.vue",
    "path": "src/App.vue",
    "kind": "file",
    "language": "vue",
    "content": "<template>hello</template>\n",
    "saveStatus": "saved",
    "binary": false
  }
}
```

```bash
curl --request GET "${BASE}/api/v1/workspaces/${WORKSPACE_ID}/files/${FILE_ID}" \
  --header "Authorization: Bearer ${TOKEN}" \
  --header "Accept: application/json"
```

### 11.3 保存文件

`PUT /api/v1/workspaces/{id}/files/{fileId}` 的请求体至少包含相对路径和 UTF-8 内容：

```json
{
  "path": "src/App.vue",
  "content": "<template>updated</template>\n"
}
```

服务端会规范化路径，并拒绝绝对路径、`..` 越出 workspace root、符号链接越界和 `.git/` 元数据路径的请求，成功返回 `200` 和保存后的文件摘要。超过 1 MB 或无法严格按 UTF-8 解码的文件返回 `binary: true`、`content: null`，不可编辑和保存。

### 11.4 删除文件或目录

`DELETE /api/v1/workspaces/{id}/files/{fileId}` 使用服务端返回的文件树 `id`，不接受客户端路径替代 `fileId`。文件删除直接移除目标；目录删除递归移除目录及其子项。工作区根目录、`.git/`、符号链接、越界路径和不存在目标均返回 `400 VALIDATION_ERROR`，不会影响其它工作区。

成功响应：

```json
{ "deleted": true }
```

```bash
curl --request DELETE "${BASE}/api/v1/workspaces/${WORKSPACE_ID}/files/${FILE_ID}" \
  --header "Authorization: Bearer ${TOKEN}"
```

删除的受管文件会写入同步 outbox，并记录 `CODING_FILE_DELETED` 审计事件；普通 `git/` 可删除，隐藏 `.git/` 不可删除。

### 11.5 Coding 工作台终端

`POST /api/v1/workspaces/{id}/terminal` 请求体为：

```json
{
  "command": "git status --short"
}
```

当前 POC 白名单命令为 `pwd`、`ls`、`git`、`npm`、`pnpm` 和 `mvn`。服务端不经过 shell 拼接，所有进程工作目录固定为目标 workspace root，并限制命令参数、输出长度和执行时长。未通过白名单或边界校验返回 `403 FORBIDDEN`。

### 11.6 会话工作区终端

会话页使用更严格的解释器接口，不启动 shell，也不会把命令拼接后交给操作系统执行：

```http
POST /api/v1/workspaces/{id}/terminal/exec
Content-Type: application/json
```

认证要求为 Bearer Access Token 和 `menu:projects`；工作区必须属于当前平台且当前用户可访问。`id` 为必填 UUID；请求体不接受 Query、form 参数、Cookie 或幂等键。

| 字段 | 位置 | 类型 | 必填 | 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `id` | path | UUID | 是 | 当前用户可访问的工作区 | 目标工作区标识 |
| `command` | JSON body | string | 是 | 非空，最长 512 字符 | 单条受控命令 |
| `cwd` | JSON body | string | 否 | 最长 512 字符；缺省为 `/` | 虚拟当前目录，始终限制在工作区根目录内 |

允许的命令及参数范围由服务端解释器固定：`help`、`pwd`、`cd`、`ls`、`cat`、`head`、`tail`、`tree`、`find`、`du`。其中 `head/tail` 的行数最多 500，`tree` 深度最多 5，`find` 最多返回 200 条；输出最多返回 64,000 字符。`clear` 仅由前端本地处理，资料上传统一使用 `POST /materials`，不再提供终端上传命令或接口。

成功响应为 `200 OK`，使用统一 `code/message/data` envelope，`data` 结构如下：

```json
{
  "output": "git/\nreferences/\n",
  "cwd": "/",
  "exitCode": 0,
  "truncated": false
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `data.output` | string | 可直接渲染的 ANSI 文本；最多 64,000 字符 |
| `data.cwd` | string | 命令执行后的虚拟当前目录 |
| `data.exitCode` | integer | 命令结果；`0` 成功，路径/参数错误通常为 `1`，未知命令为 `127` |
| `data.truncated` | boolean | 输出是否因长度限制被截断 |

调用示例：

```bash
curl --request POST 'http://localhost:8080/api/v1/workspaces/<WORKSPACE_ID>/terminal/exec' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"command":"ls -l","cwd":"/"}'
```

缺少或失效 Token 返回 `401 UNAUTHORIZED`；工作区不存在、跨平台或当前用户无权访问返回 `404 NOT_FOUND`；工作区已归档且操作不允许时返回 `409 WORKSPACE_ARCHIVED`；`command` 为空或字段超长返回 `400 VALIDATION_ERROR`。命令不在白名单、路径不存在或文件读取失败属于命令结果，不会伪装成 HTTP 成功：接口仍返回 `200`，由 `data.exitCode` 和 `data.output` 表达失败；错误响应仍遵循统一错误根结构并包含 `X-Trace-Id`。

## 12. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/workspaces' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"projectId":31,"name":"支付流程验证","branch":"feat/payment-flow","tags":["探索","前端"]}'
```
