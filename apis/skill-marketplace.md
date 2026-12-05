# Skill 广场 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | Skill 广场资源管理（`skill-marketplace`） |
| 基础 URL / 版本 | `/api/v1` |
| 模块职责 | 上传、审核、启停、发布/下架、下载和删除 Skill 包 |
| 文件存储 | Dinghai File Storage；开发/测试使用隔离的 local 根目录 |
| 数据隔离 | 所有资源按当前认证用户的 `platformId` 隔离 |
| 认证 | Bearer Access Token；错误响应包含 `errorCode`、`message`、`traceId` |

项目引用、项目选择和运行时 Skill 注入不属于本接口范围。

### 1.1 Controller / route 覆盖表

| Controller | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `SkillController` | `GET /api/v1/skills` | [查询 Skill Tab](#21-查询-skill-tab) | 已覆盖 |
| `SkillController` | `POST /api/v1/skills` | [上传 Skill](#22-上传-skill) | 已覆盖 |
| `SkillController` | `GET /api/v1/skills/{id}/content` | [读取 Skill 包](#23-读取-skill-包) | 已覆盖 |
| `SkillController` | `POST /api/v1/skills/{id}/review` | [审核 Skill](#24-审核-skill) | 已覆盖 |
| `SkillController` | `POST /api/v1/skills/{id}/enabled` | [启用或停用](#25-启用或停用) | 已覆盖 |
| `SkillController` | `POST /api/v1/skills/{id}/publication` | [发布或下架](#26-发布或下架) | 已覆盖 |
| `SkillController` | `DELETE /api/v1/skills/{id}` | [删除 Skill](#27-删除-skill) | 已覆盖 |

读接口要求 `platform:skill:read`、`platform:skill:manage` 或平台管理员权限
`platform:user:manage`；写接口要求 `platform:skill:manage` 或 `platform:user:manage`。
所有写接口都要求当前平台范围内的资源 ID。

## 2. 端点

### 2.1 查询 Skill Tab

`GET /api/v1/skills`

查询参数：

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `reviewStatus` | 否 | `PENDING` 表示“待审核”；`REVIEWED` 表示“已审核”，包含 `APPROVED` 和 `REJECTED`；默认 `REVIEWED` |
| `keyword` | 否 | 按名称模糊匹配，最长 128 字符 |
| `page` | 否 | 从 1 开始，默认 1 |
| `pageSize` | 否 | 1-100，默认 20 |

成功返回 `200`，使用平台统一分页结构：

```json
{
  "items": [
    {
      "id": 7,
      "name": "代码审查助手",
      "description": "检查代码质量、风险和可维护性。",
      "tags": "[\"审查\",\"质量\"]",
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
      "publicationStatus": "PUBLIC"
    }
  ],
  "page": 1,
  "pageSize": 20,
  "total": 1,
  "totalPages": 1
}
```

响应不会暴露 Dinghai `objectKey`。`version` 是 Skill 包版本；写操作携带的 `version`
参数实际上校验响应中的 `lockVersion`，用于防止并发覆盖。

### 2.2 上传 Skill

`POST /api/v1/skills`

请求必须是 `multipart/form-data`，不得手动设置 multipart boundary。

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `name` | 文本 | 是 | Skill 展示名称；服务端 trim，按不区分大小写判定同名 |
| `description` | 文本 | 否 | 描述；缺省为空字符串 |
| `tags` | 文本 | 否 | 标签 JSON 字符串；缺省为 `[]` |
| `file` | 文件 | 是 | ZIP Skill 包；根目录必须包含 `SKILL.md` |

服务端会限制压缩包原始大小、条目数和解压后总大小，并拒绝路径穿越、重复条目及不安全路径。
上传成功后状态固定为 `reviewStatus=PENDING`、`enabled=false`、`publicationStatus=OFFLINE`，返回 `201`。

同一平台内名称比较规则为 `trim + Locale.ROOT 小写`：

- 已存在同名且 `enabled=true`：返回 `409 SKILL_ENABLED_NAME_CONFLICT`，不写入新文件。
- 已存在同名但未启用：允许覆盖；包版本递增，旧审核结果清除，新资源回到待审核。
- 不同平台可以使用相同名称。

示例：

```bash
curl --request POST 'http://localhost:8080/api/v1/skills' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json' \
  --form 'name=代码审查助手' \
  --form 'description=检查代码质量、风险和可维护性。' \
  --form 'tags=["审查","质量"]' \
  --form 'file=@./code-review.zip;type=application/zip'
```

### 2.3 读取 Skill 包

`GET /api/v1/skills/{id}/content`

返回 `200` 和 Dinghai 中的 ZIP 流，响应 `Content-Type` 使用保存的文件媒体类型，并设置下载响应头。
资源不存在或不属于当前平台返回 `404 SKILL_NOT_FOUND`。内容读取不改变审核、启用或发布状态。

### 2.4 审核 Skill

`POST /api/v1/skills/{id}/review`

请求体：

```json
{"decision":"APPROVE","comment":null,"version":0}
```

`decision` 只能是 `APPROVE` 或 `REJECT`。驳回时 `comment` 必填；通过时服务端记录当前认证用户名。
只有 `PENDING` 资源可以审核，成功返回 `200` 和最新 Skill 摘要。

### 2.5 启用或停用

`POST /api/v1/skills/{id}/enabled`

请求体：`{"enabled":true,"version":1}`。

只有审核通过的资源允许启用；停用会自动下架。成功返回 `200`。审核未通过返回
`409 SKILL_REVIEW_REQUIRED`；版本过期返回 `409 SKILL_VERSION_CONFLICT`。

### 2.6 发布或下架

`POST /api/v1/skills/{id}/publication`

请求体：`{"published":true,"version":2}`。

发布要求资源已审核通过且已启用；下架只会将公共状态改为 `OFFLINE`，不会自动停用。
成功返回 `200` 和最新 Skill 摘要。

### 2.7 删除 Skill

`DELETE /api/v1/skills/{id}?version=3`

只有 `enabled=false` 且 `publicationStatus=OFFLINE` 的资源允许删除。删除成功返回 `204`，同时清理 Dinghai 对象。
前端必须先进行明确确认；删除失败时不得从列表中乐观移除资源。

## 3. 状态与并发约定

```text
上传/覆盖 -> PENDING + disabled + OFFLINE
PENDING --审核通过--> APPROVED --启用--> enabled=true --发布--> PUBLIC
PENDING --驳回--> REJECTED + disabled + OFFLINE
PUBLIC --下架--> OFFLINE
enabled=true --停用--> enabled=false + OFFLINE
```

覆盖未启用同名资源会递增 `version` 并重置为待审核；所有审核、启停、发布/下架和删除请求都必须携带当前
`lockVersion` 作为请求体或查询参数中的 `version`。

## 4. 错误响应

所有错误返回 `application/json`：

```json
{
  "errorCode": "SKILL_VERSION_CONFLICT",
  "message": "Skill 版本已发生变化",
  "traceId": "trace_example_001",
  "details": {}
}
```

常见错误：

| HTTP | `errorCode` | 场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` / `SKILL_INVALID_RESOURCE` | 参数、multipart 或 Skill ZIP 不合法 |
| 401 | `UNAUTHORIZED` | 未认证或会话无效 |
| 403 | `FORBIDDEN` | 缺少 Skill 读/写权限 |
| 404 | `SKILL_NOT_FOUND` | 资源不存在或不属于当前平台 |
| 409 | `SKILL_REVIEW_REQUIRED` | 未审核通过就启用/发布 |
| 409 | `SKILL_ENABLED_NAME_CONFLICT` | 已启用同名资源禁止覆盖 |
| 409 | `SKILL_DELETE_NOT_ALLOWED` | 删除时仍启用或仍公开 |
| 409 | `SKILL_VERSION_CONFLICT` | 并发版本过期 |
| 409 | `SKILL_INVALID_STATE` | 状态机不允许当前操作 |
| 500 | `INTERNAL_ERROR` | 未预期服务端错误 |

错误响应不返回文件内容、对象 Key、服务端堆栈或其它平台的资源信息。
