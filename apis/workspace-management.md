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

## 2. 路由覆盖

| 方法 | 路由 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/workspaces?projectId={id}` | 查询全部或指定项目工作区 |
| GET | `/api/v1/workspaces/{id}` | 查询工作区详情 |
| POST | `/api/v1/workspaces` | 创建工作区并创建初始化任务 |
| POST | `/api/v1/workspaces/{id}/clone` | 克隆工作区目录和配置 |
| DELETE | `/api/v1/workspaces/{id}` | 删除工作区、任务、快照和目录 |
| POST | `/api/v1/workspaces/{workspaceId}/tasks/{taskId}/cancel` | 取消排队或执行中任务 |
| POST | `/api/v1/workspaces/{workspaceId}/tasks/{taskId}/retry` | 重试失败或已取消任务 |
| GET | `/api/v1/workspaces/{id}/snapshots` | 查询快照 |
| POST | `/api/v1/workspaces/{id}/snapshots` | 创建文件快照 |
| POST | `/api/v1/workspaces/{workspaceId}/snapshots/{snapshotId}/restore` | 恢复快照内容 |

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

## 5. 错误契约

| HTTP | errorCode | 场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 缺少项目、名称或字段超限 |
| 404 | `NOT_FOUND` | 工作区、项目、任务或快照不存在/不属于当前平台 |
| 409 | `CONFLICT` | 同项目工作区名称冲突、路径边界或乐观锁冲突 |
| 409 | `WORKSPACE_TASK_INVALID` | 任务当前状态不允许取消/重试 |
| 401 | `UNAUTHORIZED` | 缺少或失效 Access Token |
| 500 | `INTERNAL_ERROR` | 目录创建、复制、恢复等服务端 IO 失败 |

## 6. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/workspaces' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"projectId":31,"name":"支付流程验证","branch":"feat/payment-flow","tags":["探索","前端"]}'
```
