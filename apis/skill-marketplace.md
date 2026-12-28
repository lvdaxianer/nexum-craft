# Skill 广场 REST API

## 1. 模块概览

| 项目 | 内容 |
| --- | --- |
| 基础 URL | `/api/v1` |
| 模块职责 | Skill 广场与个人 Skill ZIP 上传、版本审核、当前版本切换、启停、发布/下架、Runtime 全局引用、下载和删除 |
| 文件存储 | Dinghai File Storage；开发/测试使用隔离的 local 根目录 |
| 数据隔离 | 所有逻辑 Skill 与版本按当前认证用户的 `platformId` 隔离 |
| 认证 | Bearer Access Token + `menu:marketplace:skill`；读接口还需要 `platform:skill:read`、`platform:skill:manage` 或 `platform:user:manage`，写接口还需要 `platform:skill:manage` 或 `platform:user:manage`；错误响应包含 `errorCode`、`message`、`traceId` |

项目引用、项目选择和运行时 Session 私有 Skill 注入不属于本接口范围。一次上传只接收一个 ZIP 文件，但一个 ZIP 可以创建多个独立 Skill。
Skill 被复制到独立会话后使用物理文件快照；后续版本上传或切换不会改变既有会话文件。
Runtime Global Registry 引用是平台级显式操作，与 PUBLIC 发布状态独立；场景模板选择的 Skill 始终以 Session 私有 Skill 注入，不会自动成为全局 Skill。

除 Skill 内容下载文件流外，JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；本文对象和分页示例展示 `data` 内层。

### 1.1 路由覆盖

| Controller | 对外端点 | 说明 |
| --- | --- | --- |
| `SkillController` | `GET /api/v1/skills` | 查询按逻辑 Skill 聚合的已审核/待审核 Tab |
| `SkillController` | `GET /api/v1/skills/options` | 查询可用于项目和场景模板绑定的公共 Skill |
| `SkillController` | `POST /api/v1/skills` | 上传一个 ZIP，批量创建新版本 |
| `SkillController` | `GET /api/v1/skills/mine` | 查询当前用户的个人 Skill |
| `SkillController` | `POST /api/v1/skills/mine` | 上传个人 Skill，成功后直接可用 |
| `SkillController` | `PUT /api/v1/skills/mine/{id}` | 将公共 Skill 加入当前用户个人库 |
| `SkillController` | `DELETE /api/v1/skills/mine/{id}` | 移除当前用户的公共 Skill 绑定 |
| `SkillController` | `GET /api/v1/skills/{id}/versions` | 查询版本历史 |
| `SkillController` | `GET /api/v1/skills/{id}/content` | 下载当前版本（兼容路由） |
| `SkillController` | `GET /api/v1/skills/{id}/versions/{version}/content` | 下载指定版本 |
| `SkillController` | `POST /api/v1/skills/{id}/review` | 审核当前版本的兼容路由 |
| `SkillController` | `POST /api/v1/skills/{id}/versions/{version}/review` | 审核指定版本 |
| `SkillController` | `POST /api/v1/skills/{id}/versions/{version}/current` | 显式切换当前版本 |
| `SkillController` | `POST /api/v1/skills/{id}/enabled` | 启用或停用逻辑 Skill |
| `SkillController` | `POST /api/v1/skills/{id}/publication` | 发布或下架逻辑 Skill |
| `SkillController` | `POST /api/v1/skills/{id}/global` | 将当前 Skill 注册到 Runtime Global Registry |
| `SkillController` | `DELETE /api/v1/skills/{id}/global` | 取消 Runtime Global Registry 引用 |
| `SkillController` | `DELETE /api/v1/skills/{id}` | 删除逻辑 Skill 及全部版本 |

读接口要求 `platform:skill:read`、`platform:skill:manage` 或平台管理员权限；写接口要求
`platform:skill:manage` 或平台管理员权限。所有写接口都要求当前平台范围内的资源 ID。

## 2. 端点

### 2.1 查询审核 Tab

`GET /api/v1/skills`

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `reviewStatus` | 否 | `PENDING` 表示“待审核”；`REVIEWED` 表示“已审核”，包含 `APPROVED` 和 `REJECTED`；默认 `REVIEWED` |
| `keyword` | 否 | 按逻辑 Skill 名称模糊匹配，最长 128 字符 |
| `page` | 否 | 从 1 开始，默认 1 |
| `pageSize` | 否 | 1-100，默认 20 |

返回统一分页结构。每个 Tab 中每个逻辑 Skill 最多一行，版本差异通过版本历史查看。已审核 Tab 返回逻辑 Skill 的当前版本；待审核 Tab 返回该逻辑 Skill 版本号最大的待审核版本。`current` 表示返回版本是否是逻辑 Skill 的当前版本：

```json
{
  "items": [{
    "id": 7,
    "name": "代码审查助手",
    "description": "检查代码质量、风险和可维护性。",
    "tags": "[]",
    "originalFilename": "code-review.zip",
    "contentType": "application/zip",
    "fileSize": 18342,
    "sha256": "039058c6...",
    "version": 2,
    "lockVersion": 3,
    "reviewStatus": "APPROVED",
    "reviewComment": null,
    "reviewedBy": "admin",
    "reviewedAt": "2026-12-05T08:00:00Z",
    "enabled": true,
    "publicationStatus": "PUBLIC",
    "current": true,
    "resourceLockVersion": 9,
    "globalReferenced": false
  }],
  "page": 1,
  "pageSize": 20,
  "total": 1,
  "totalPages": 1
}
```

`lockVersion` 是版本审核并发锁；`resourceLockVersion` 是逻辑 Skill 启停、发布、删除和当前版本切换的并发锁。
响应不会暴露 Dinghai `objectKey`。

### 2.2 查询可绑定 Skill 选项

`GET /api/v1/skills/options`

选项接口只读取当前已审核、已启用、已发布版本的数据库投影，并按非空 `objectKey` 组装结果；列表阶段不逐条探测对象存储。创建模板、绑定项目或发布资源时仍会在最终门禁处校验对象是否真实存在，避免列表请求被远程存储延迟放大。

该接口供新建项目和场景模板表单使用，只返回当前版本已审核、已启用、已发布且未逻辑删除的公共 Skill。
它与审核列表的可见性语义不同，不返回已审核但停用或下架的资源。

返回值是 `SkillResponse` 数组，使用统一 `code/message/data` 响应封装。

### 2.3 上传 Skill 版本

`POST /api/v1/skills`

请求必须是 `multipart/form-data`，只包含一个 `file` 字段，不得手动设置 multipart boundary。

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `file` | 文件 | 是 | ZIP Skill 包；多 Skill 包按顶层 Skill 文件夹处理，每个文件夹必须包含直接子路径 `SKILL.md`；兼容单个根目录 `SKILL.md` |

服务端限制 ZIP 原始大小 100 MB、条目数 2000、解压后总大小 500 MB，并拒绝路径穿越、重复条目及不安全路径。
扁平包名称取 ZIP 文件名去掉 `.zip`；单目录包名称取唯一顶层目录名。服务端从 `SKILL.md` frontmatter 的
`description` 字段提取描述，标签固定为空数组。

多 Skill ZIP 形如 `zz.zip/A/SKILL.md`、`zz.zip/B/SKILL.md`、`zz.zip/C/SKILL.md`；每个顶层目录必须包含直接子路径
`<目录名>/SKILL.md`。根目录普通文件会被忽略，不参与 Skill 解析和上传。服务端为每个目录生成独立资源和独立 ZIP 对象；任一目录非法、同批次名称重复或对象存储失败时整批失败，不返回部分资源。

成功响应统一为批量结构，即使只有一个 Skill 也返回 `data.skills`：

```json
{
  "skills": [
    { "id": "<uuid>", "name": "A", "version": 1, "reviewStatus": "PENDING", "enabled": false, "publicationStatus": "OFFLINE" },
    { "id": "<uuid>", "name": "B", "version": 1, "reviewStatus": "PENDING", "enabled": false, "publicationStatus": "OFFLINE" }
  ]
}
```

```bash
curl --request POST "$BASE/api/v1/skills" \
  --header "Authorization: Bearer $TOKEN" \
  --form 'file=@zz.zip'
```

首次上传创建 v1；同一平台同名上传创建下一个递增版本。旧版本对象、审核结果和版本号永久保留，逻辑 Skill
的当前投影不自动改变。新版本固定为 `PENDING`、停用、下架；审核通过后仍需显式切换才成为当前版本。
同一逻辑 Skill 已存在相同 SHA 时返回 `409 SKILL_DUPLICATE_VERSION_CONTENT`，不会留下新对象。

### 2.4 个人 Skill

个人接口复用 Skill 广场的 ZIP 结构、路径安全、大小、条目数量、批量原子性和版本化规则。
`POST /api/v1/skills/mine` 的上传资源写入当前认证用户的 `ownerId` 范围，版本直接为
`APPROVED`、启用且可用于个人会话，不进入人工审核队列；一个 ZIP 中解析出的每个 Skill 都会创建独立资源，
响应 `data.skills` 必须返回全部创建资源，并为每个资源记录成功上传审计。
个人资源不会出现在 Skill 广场或公共选项中，但会出现在该用户的个人库中。

`GET /api/v1/skills/mine` 返回当前用户自己上传的资源，以及通过
`PUT /api/v1/skills/mine/{id}` 加入的公共资源。加入操作要求目标公共 Skill 当前已审核、启用、发布；
重复加入保持幂等。`DELETE /api/v1/skills/mine/{id}` 只解除公共资源绑定，不删除公共资源。
个人资源和绑定均按当前认证用户及 `platformId` 隔离，跨用户或跨平台资源统一按不存在处理。

个人资源响应额外包含 `personal: true`；公共资源响应为 `personal: false`。

### 2.5 查询版本历史

`GET /api/v1/skills/{id}/versions?page=1&pageSize=20`

返回 `SkillVersionResponse` 分页。版本摘要包含版本描述、文件名、大小、SHA、审核状态、审核意见、审核人、审核时间
和 `current` 标记；不返回对象存储 Key。

### 2.6 下载内容

`GET /api/v1/skills/{id}/content` 下载逻辑 Skill 的当前版本，保留原有兼容语义。

`GET /api/v1/skills/{id}/versions/{version}/content` 下载指定版本。两个路由都返回 Dinghai 中的 ZIP 流，内容类型和长度
取对应版本保存的元数据；读取不会改变审核、启用、发布或当前版本状态。

### 2.7 审核版本

`POST /api/v1/skills/{id}/versions/{version}/review`

请求体：

```json
{"decision":"APPROVE","comment":null,"version":3}
```

`decision` 只能是 `APPROVE` 或 `REJECT`；驳回时 `comment` 必填，通过时记录当前认证用户名。
`version` 是该版本记录的 `lockVersion`。只有 `PENDING` 版本可审核。旧的
`POST /api/v1/skills/{id}/review` 保留为当前版本兼容路由。

### 2.8 切换当前版本

`POST /api/v1/skills/{id}/versions/{version}/current`

请求体：`{"version":9}`，其中 `version` 是逻辑 Skill 的 `resourceLockVersion`。
目标版本必须审核通过；否则返回 `409 SKILL_REVIEW_REQUIRED`。成功后只更新逻辑 Skill 的当前投影，旧版本文件和审核记录不变。
切换不会自动改变启用或发布状态。

### 2.9 启用、停用、发布和下架

启停：`POST /api/v1/skills/{id}/enabled`，请求体 `{"enabled":true,"version":9}`。
发布：`POST /api/v1/skills/{id}/publication`，请求体 `{"published":true,"version":9}`。

启用和发布只作用于逻辑 Skill 的当前版本；启用要求当前版本已审核通过，发布要求已审核且已启用。
停用自动下架；下架不会自动停用。请求中的 `version` 校验逻辑 Skill 的 `resourceLockVersion`。

### 2.10 引用或取消 Runtime 全局 Skill

引用：`POST /api/v1/skills/{id}/global`，请求体为 `{"version":9}`，其中 `version` 是逻辑 Skill 的
`resourceLockVersion`。只有当前版本、审核状态为 `APPROVED` 且已启用的 Skill 可以引用；是否 `PUBLIC`
不影响引用。成功返回最新的 `SkillResponse`，其中 `globalReferenced` 为 `true`。

```bash
curl -X POST "$BASE/api/v1/skills/7/global" \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"version":9}'
```

取消：`DELETE /api/v1/skills/{id}/global?version=9`。成功返回最新的 `SkillResponse`，其中
`globalReferenced` 为 `false`。重复引用和重复取消均为幂等操作，但仍校验资源锁版本。

```bash
curl -X DELETE "$BASE/api/v1/skills/7/global?version=9" \
  -H "Authorization: Bearer $TOKEN"
```

引用时服务端将当前版本 ZIP 安全物化到 Runtime 全局目录，再按 `{name,path}` 注册；不会依赖 Runtime 返回的资源 ID。
下列操作会先取消全局引用，Runtime 注销失败则原操作失败且保留 `globalReferenced=true`：驳回、上传/编辑新版本、切换当前版本、停用和删除。
重试成功注销后才允许继续变更。

### 2.11 删除 Skill

`DELETE /api/v1/skills/{id}?version=9`

只有逻辑 Skill 已停用且已下架时允许删除。删除成功返回 `204`，并清理该逻辑 Skill 的全部版本对象和元数据。

## 3. 状态与并发约定

```text
上传 -> 新版本 PENDING + disabled + OFFLINE
PENDING --审核通过--> APPROVED
APPROVED --显式切换--> 当前版本投影
当前版本 --启用--> enabled=true --发布--> PUBLIC
PENDING --驳回--> REJECTED + disabled + OFFLINE
PUBLIC --下架--> OFFLINE
enabled=true --停用--> enabled=false + OFFLINE
```

版本记录的文件元数据、对象 Key、SHA 和审核结果不可被后续上传覆盖。所有审核操作携带版本 `lockVersion`；
当前切换、启停、发布/下架和删除携带逻辑 Skill 的 `resourceLockVersion`。

## 4. 错误响应

```json
{
  "errorCode": "SKILL_VERSION_CONFLICT",
  "message": "Skill 版本已发生变化",
  "traceId": "trace_example_001",
  "details": {}
}
```

| HTTP | `errorCode` | 场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` / `SKILL_INVALID_RESOURCE` | 参数、multipart 或 Skill ZIP 不合法；若名称或 `description` 超限，`message` 会指出具体 Skill、字段和允许长度 |
| 401 | `UNAUTHORIZED` | 未认证或会话无效 |
| 403 | `FORBIDDEN` | 缺少 Skill 读/写权限 |
| 404 | `SKILL_NOT_FOUND` | 资源或版本不存在，或不属于当前平台 |
| 409 | `SKILL_REVIEW_REQUIRED` | 未审核通过就启用、发布或切换当前版本 |
| 409 | `SKILL_DUPLICATE_VERSION_CONTENT` | 同一逻辑 Skill 重复上传相同 SHA |
| 409 | `SKILL_DELETE_NOT_ALLOWED` | 删除时仍启用或仍公开 |
| 409 | `SKILL_VERSION_CONFLICT` | 并发锁版本过期 |
| 409 | `SKILL_INVALID_STATE` | 状态机不允许当前操作 |
| 409 | `SKILL_GLOBAL_REFERENCE_NOT_ALLOWED` | 当前版本未审核通过、未启用或不是可引用状态 |
| 503 | `SKILL_GLOBAL_RUNTIME_UNAVAILABLE` | Runtime 全局注册/注销失败 |
| 503 | `SKILL_PROVISION_FAILED` | 当前版本 ZIP 无法物化到 Runtime 全局目录 |
| 500 | `INTERNAL_ERROR` | 未预期服务端错误 |

错误响应不返回文件内容、对象 Key、服务端堆栈或其它平台的资源信息。
