# 会话来源准备契约

## 1. 契约边界

本文描述一个会话进入工作区时的 Git 来源准备数据和运行时状态，不新增独立的 HTTP Controller。数据由项目初始化和工作区会话绑定接口返回：

| 数据入口 | HTTP 接口 | 说明 |
| --- | --- | --- |
| 项目初始化 | `POST /api/v1/projects/provision` | 创建项目、工作区和会话时返回 `data.repositories` |
| 初始化状态 | `GET /api/v1/projects/{id}/provisioning` | 返回最近一次初始化结果及仓库列表 |
| 会话恢复 | `GET /api/v1/workspaces/{workspaceId}/session` | 获取或创建会话绑定，并返回仓库上下文 |
| 会话归档 | `POST /api/v1/workspaces/{workspaceId}/session/archive` | 归档绑定后仍返回仓库上下文，供历史展示和后续恢复 |
| 会话恢复 | `POST /api/v1/workspaces/{workspaceId}/session/restore` | 将归档绑定恢复为可写的活动会话，并返回仓库上下文 |

项目接口的完整请求、响应和错误定义见 [项目管理 REST API](./project-management.md)；工作区会话绑定的路由级定义见 [工作区管理 REST API](./workspace-management.md)。本文只定义跨接口共享的来源准备语义。

## 2. 仓库对象

### 2.1 请求字段

项目的 `repositories` 是有序数组。每个元素包含：

| 字段 | 类型 | 必填 | 默认值/限制 | 说明 |
| --- | --- | --- | --- | --- |
| `source` | string | 是 | 最长 512 个字符 | Git 远程仓库地址 |
| `purpose` | string/null | 否 | null；最长 128 个字符 | 用途标签，例如 `前端`、`后端` |
| `branch` | string/null | 否 | `main`；最长 128 个字符 | 进入该仓库后使用的分支 |

服务端按照数组顺序保存仓库配置。它从 `source` 的最后一段去除查询串、片段和 `.git` 后缀，推导只读的 `directoryName`；实际工作区目录为 `git/<directoryName>/`。客户端不能提交或覆盖 `directoryName`。

同一项目内的 `source` 或推导出的目录名重复时，请求失败；目录名包含路径穿越、路径分隔符、空值、`.` 或 `..` 时也失败。非 Git 项目提交 `repositories` 会返回 `400 PROJECT_REPOSITORY_INVALID`。

### 2.2 响应字段

响应元素在请求字段之上增加：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `directoryName` | string | 服务端推导的仓库目录名 |
| `status` | string | `PENDING`、`PROCESSING`、`READY` 或 `FAILED` |
| `errorCode` | string/null | 该仓库失败原因；成功时为 null |
| `errorMessage` | string/null | 面向调用方的安全错误信息 |
| `retryable` | boolean | 失败是否可以只重试该仓库 |

项目详情和项目初始化响应会始终保留 `repositories` 数组；没有仓库时返回 `[]`，不返回 `null`。项目初始化阶段只创建隔离目录和会话绑定，进入会话后由 AI 负责 Clone/Checkout；运行时只接收非敏感的来源准备结果，不接收任何 Git 私钥、Passphrase 或 Token。

## 3. 兼容单仓库客户端

`source` 和 `branch` 是旧客户端兼容字段：

- 请求不带 `repositories` 时，`type=git` 使用 `source` 和 `branch` 生成一个仓库元素；缺省分支为 `main`。
- 请求同时带非空 `repositories` 时，以数组为准；首个元素同步为兼容字段 `source` 和 `branch`。
- 新客户端应优先使用 `repositories`，不要依赖 `source` 表达多个仓库。
- `folder` 与 `blank` 项目不准备 Git 来源；其工作区分支固定为 `无 Git 分支`。

因此，以下项目会在本地工作区得到两个相互独立的目录：

```text
<workspace>/
└── git/
    ├── orders-web/
    └── orders-api/
```

## 4. 运行时状态与重试

来源准备按仓库独立处理，顺序与 `repositories` 保持一致：

```text
PENDING → PROCESSING → READY
                     └→ FAILED
```

- `READY`：该仓库已由 AI 在当前工作区准备完成，后续进入同一会话不得重复克隆。
- `FAILED` 且 `retryable=true`：只允许对当前失败仓库重试；已成功仓库的目录和上下文必须保留。
- `FAILED` 且 `retryable=false`：展示错误并要求用户修正来源、凭据或分支后重新提交。
- 已有 `PROCESSING` 任务时重复进入会话不得创建第二次准备任务。
- 所有仓库完成后，客户端清理一次性来源准备提示，但保留项目配置和会话恢复信息。

错误字段示例：

```json
{
  "source": "https://git.example.com/group/orders-api.git",
  "purpose": "后端",
  "branch": "develop",
  "directoryName": "orders-api",
  "status": "FAILED",
  "errorCode": "GIT_AUTH_FAILED",
  "errorMessage": "仓库凭据无效",
  "retryable": true
}
```

调用方不得把仓库 URL、凭据、命令输出或服务器绝对路径写入用户可见错误；只展示 `errorMessage`，并使用 `retryable` 决定是否显示重试入口。

## 5. AI 执行边界

会话建立后，客户端只向 AI 发送仓库来源、分支、用途和安全的相对目标目录。AI 使用当前工作区提供的受控 shell/read/write 工具执行 Clone 或 Checkout，并在会话消息中反馈每个仓库的成功、失败和可重试原因。服务端 provisioning 不直接执行 Git Clone，因此网络、凭据和命令输出失败不会阻断项目与会话创建；失败仓库进入 `FAILED` 后只允许重试该仓库。

## 6. 权限和归档边界

上述数据只在当前用户有权访问的项目或工作区范围内返回，并遵循 `/api/v1` 的 Bearer Access Token 和平台隔离要求。项目或工作区归档后仍可查询已保存的来源元数据，但不能进入活动会话或执行新的写操作；恢复项目和工作区后，客户端可按状态继续恢复会话准备。
