# 工作区管理 REST API

## 1. 资源边界

| 内容 | 契约 |
| --- | --- |
| 基础 URL | `/api/v1` |
| 认证 | Bearer Access Token |
| 数据隔离 | 所有工作区、任务和快照按 `nexum.platform-id` 隔离 |
| 项目边界 | 工作区必须绑定当前平台项目；跨平台或不存在项目返回 `404 NOT_FOUND` |
| 物理目录 | `${nexum.workspace-root}/{platformId}/projects/{projectId}/{workspaceId}` |
| 快照目录 | `${nexum.workspace-root}/{platformId}/snapshots/{workspaceId}/{snapshotId}` |

服务端只接受项目 ID、名称、分支和标签，项目名称、类型和物理路径从后端项目及工作区配置推导，不信任前端提交的路径。

除明确的 `204 No Content` 删除响应外，JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；本文工作区、Coding 和快照示例展示 `data` 内层。

## 2. 路由覆盖

| 方法 | 路由 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/workspaces?projectId={id}` | 查询全部或指定项目工作区 |
| GET | `/api/v1/workspaces/{id}` | 查询工作区详情 |
| GET | `/api/v1/workspaces/{id}/branches` | Git 工作区查询远程分支 |
| POST | `/api/v1/workspaces` | 创建工作区并创建初始化任务 |
| POST | `/api/v1/workspaces/{id}/clone` | 按分支 Fork 工作区配置 |
| DELETE | `/api/v1/workspaces/{id}` | 删除工作区、任务、快照和目录 |
| POST | `/api/v1/workspaces/{workspaceId}/tasks/{taskId}/cancel` | 取消排队或执行中任务 |
| POST | `/api/v1/workspaces/{workspaceId}/tasks/{taskId}/retry` | 重试失败或已取消任务 |
| GET | `/api/v1/workspaces/{id}/snapshots` | 查询快照 |
| POST | `/api/v1/workspaces/{id}/snapshots` | 创建文件快照 |
| POST | `/api/v1/workspaces/{workspaceId}/snapshots/{snapshotId}/restore` | 恢复快照内容 |
| GET | `/api/v1/workspaces/{id}/sync-status` | 查询 references/artifacts 同步状态 |
| POST | `/api/v1/workspaces/{id}/sync-retry` | 重试指定 scope 的失败同步条目 |
| POST | `/api/v1/workspaces/{id}/versions` | 为 references/artifacts 生成 manual 版本 |
| GET | `/api/v1/workspaces/{id}/versions?scopeDir={scope}&page=0&size=20` | 查询 baseline/manual 版本列表 |
| GET | `/api/v1/workspaces/{workspaceId}/versions/{versionId}?page=0&size=50` | 查询版本元数据及分页 manifest |
| POST | `/api/v1/workspaces/{workspaceId}/versions/{versionId}/restore` | 原子恢复 baseline/manual 版本 |
| DELETE | `/api/v1/workspaces/{workspaceId}/versions/{versionId}` | 删除 manual 版本并释放其 manifest 引用 |
| GET | `/api/v1/workspaces/{workspaceId}/diff?scopeDir=references&from=v1&to=current&page=0&size=50` | 查询版本或当前工作副本的文件级差异 |
| GET | `/api/v1/workspaces/{workspaceId}/diff/file?scopeDir=references&from=v1&to=v2&path=需求.md` | 查询单文件内容差异 |
| POST | `/api/v1/workspaces/{workspaceId}/recover` | 从最近 checkpoint 原子恢复缺失或空工作区 |
| GET | `/api/v1/workspaces/{id}/coding` | 查询工作区真实文件树、内容和差异 |
| PUT | `/api/v1/workspaces/{id}/files/{fileId}` | 保存工作区 root 内的文件 |
| POST | `/api/v1/workspaces/{id}/terminal` | 执行受控终端命令 |

项目抽屉和项目详情页使用 `projectId` 查询当前项目的工作区；项目列表页不会在弹框打开前查询全量工作区。工作区详情抽屉打开后调用 `/workspaces/{id}`，快照面板在目标工作区已确定后调用 `/workspaces/{id}/snapshots`。前端 Mock 与真实接口保持相同的请求路径和查询参数。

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

`name` 必填；`branch` 仅对 Git 工作区生效，缺省时使用 `main`。服务端会在已知远程分支列表中校验所选分支；分支不可用返回 `400 WORKSPACE_BRANCH_INVALID`。非 Git 工作区忽略 `branch` 并始终保存 `无 Git 分支`。

Git Fork 只由程序复制 `references/`、`artifacts/` 和 `other/` 等平台资源，目标 `git/` 代码目录由进入会话后的模型通过受控工具执行 Clone 和分支切换；普通文件夹 Fork 继续由程序复制目录内容。两种 Fork 都创建独立工作区和初始化任务。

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

## 4. 任务与快照状态

任务允许的状态转换：`queued/processing -> cancelled`，`failed/cancelled -> queued`。非法操作返回 `409 WORKSPACE_TASK_INVALID`，并发版本冲突返回 `409 CONFLICT`。

快照创建会复制工作区当前目录内容并写入快照元数据；恢复会先清理工作区目录，再复制快照内容。工作区删除同时删除其快照目录。

## 5. 异步同步状态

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

## 6. 版本生命周期

版本能力只覆盖 `references` 与 `artifacts`，`git` 目录不会进入 manifest、版本计数或 blob 存储。每个 scope 首次纳入版本体系时自动创建永久保留的 `baseline` v1；用户生成的版本为 `manual`，按版本号倒序返回，checkpoint 只作为异步恢复点，不出现在这里。

生成版本请求：

```json
{"scopeDir":"references","label":"支付流程初版"}
```

成功返回 `201` 及版本摘要；当前内容与最近版本一致时返回 `409 NO_CHANGES`。摘要包含 `versionNo`、`kind`、`fileCount`、`totalBytes`、`manifestHash`、`createdBy` 和 `createdAt`。版本详情的 `files` 使用 `page`/`size` 分页，条目只暴露相对路径、blob hash 和文件大小，不返回物理目录。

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

## 7. 版本差异

差异接口只接受同一工作区、同一受管目录内的 `current` 或 `vN` 引用；版本按用户可见的 baseline/manual 版本号解析，内部 checkpoint 不可作为比较端点。工作副本侧实时构建临时 manifest，不创建版本记录，也不读取 `git` 目录。

文件级清单接口：

```text
GET /api/v1/workspaces/{workspaceId}/diff
    ?scopeDir=references&from=v1&to=current&page=0&size=50
```

返回 `added`、`modified`、`deleted` 文件及 `sizeFrom`、`sizeTo`。文本文件返回 `addLines`、`delLines`；二进制文件返回 `binary=true`，超过 2 MiB 的文本文件返回 `truncated=true`，两者都不返回内容级 diff。结果按虚拟路径排序并分页，`size` 范围为 1–200。

单文件接口：

```text
GET /api/v1/workspaces/{workspaceId}/diff/file
    ?scopeDir=references&from=v1&to=v2&path=需求.md
```

成功响应包含 `fromContent`、`toContent`、`binary`、`truncated`、大小和行数统计。二进制、超大文件或不存在于两侧的路径不会泄露物理目录；跨平台工作区、无效版本引用、绝对路径和 `..` 路径统一返回安全错误。

## 8. 灾备恢复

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

## 9. 错误契约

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
| 400 | `BASELINE_IMMUTABLE` | baseline 或内部 checkpoint 不允许删除 |
| 400 | `VALIDATION_ERROR` | `sync-retry` 的 `scopeDir` 不是 `references` 或 `artifacts` |
| 503 | `WORKSPACE_RECOVERY_FAILED` | checkpoint 内容不可用或恢复切换失败，可重试 |
| 401 | `UNAUTHORIZED` | 缺少或失效 Access Token |
| 500 | `INTERNAL_ERROR` | 目录创建、复制、恢复等服务端 IO 失败 |

## 10. Coding 工作台

### 10.1 查询文件和输出

`GET /api/v1/workspaces/{id}/coding` 读取工作区 root 下的真实文件树。响应中的 `files[].path` 始终是相对 workspace root 的路径；没有文件时返回空数组，`terminalLines` 和 `diffLines` 也返回空数组。

```json
{
  "files": [
    {
      "id": "c3JjL0FwcC52dWU",
      "name": "App.vue",
      "path": "src/App.vue",
      "kind": "file",
      "language": "vue",
      "content": "<template>hello</template>\n",
      "saveStatus": "saved"
    }
  ],
  "terminalLines": [],
  "diffLines": []
}
```

### 10.2 保存文件

`PUT /api/v1/workspaces/{id}/files/{fileId}` 的请求体至少包含相对路径和 UTF-8 内容：

```json
{
  "path": "src/App.vue",
  "content": "<template>updated</template>\n"
}
```

服务端会规范化路径，并拒绝绝对路径或 `..` 越出 workspace root 的请求，成功返回 `200` 和保存后的文件摘要。

### 10.3 受控终端

`POST /api/v1/workspaces/{id}/terminal` 请求体为：

```json
{
  "command": "git status --short"
}
```

当前 POC 白名单命令为 `pwd`、`ls`、`git`、`npm`、`pnpm` 和 `mvn`。服务端不经过 shell 拼接，所有进程工作目录固定为目标 workspace root，并限制命令参数、输出长度和执行时长。未通过白名单或边界校验返回 `403 FORBIDDEN`。

## 11. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/workspaces' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"projectId":31,"name":"支付流程验证","branch":"feat/payment-flow","tags":["探索","前端"]}'
```
