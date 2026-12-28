# 项目资料库 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 项目资料库（`project-materials`） |
| 文档路径 | `apis/project-materials.md` |
| 模块职责 | 管理项目内可在线编辑的文本资料与可下载附件，支持搜索和生命周期 |
| 基础 URL / 版本 | `/api/v1` |
| 通用认证与约定 | 使用已认证用户主体，响应使用 `ApiResponse` 包裹；时间为 ISO-8601；列表分页参数从 1 开始，`pageSize` 最大 100；响应 Cookie 不适用 |

### 1.1 Controller/route 覆盖表

| Controller / 路由归属 | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `ProjectMaterialController` | `GET/POST /projects/{projectId}/materials` | 2、3、4 | 已覆盖 |
| `ProjectMaterialController` | `GET/PUT /projects/{projectId}/materials/{materialId}` | 5、6 | 已覆盖 |
| `ProjectMaterialController` | `GET /projects/{projectId}/materials/{materialId}/download` | 7 | 已覆盖 |
| `ProjectMaterialController` | `POST /projects/{projectId}/materials/{materialId}/deprecate` | 8 | 已覆盖 |
| `ProjectMaterialController` | `POST /projects/{projectId}/materials/{materialId}/restore` | 9 | 已覆盖 |
| `ProjectMaterialController` | `GET /projects/{projectId}/materials/ai-search` | 10 | 已覆盖 |
| `ProjectMaterialController` | `GET /projects/{projectId}/materials/ai-read/{materialId}` | 11 | 已覆盖 |

所有路径中的 `projectId` 和 `materialId` 均为 UUID。调用者只能访问自己有权访问的项目，项目已归档时仍可读取资料，写操作返回 `PROJECT_ARCHIVED`。

## 2. 分页查询项目资料

### 2.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询项目资料列表 |
| 接口用途 | 打开资料库、按关键字筛选资料 |
| 权限要求 | Bearer 认证；项目所有者或平台管理员 |
| 幂等性 | 只读幂等 |

```http
GET /api/v1/projects/{projectId}/materials?keyword=退款&includeDeprecated=false&groupName=财务&kind=pdf&page=1&pageSize=20
```

| 参数 | 位置 | 类型 | 必填 | 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `projectId` | path | UUID | 是 | 项目 ID | 项目边界 |
| `keyword` | query | string | 否 | 任意文本 | 匹配标题、正文、分组和标签 |
| `includeDeprecated` | query | boolean | 否 | 默认 `false` | 是否包含已废弃资料 |
| `groupName` | query | string | 否 | 最长 128 字符 | 按分组名称精确筛选，空值不筛选 |
| `kind` | query | string | 否 | `markdown` / `pdf` / `word` / `excel` / `image` / `all` | 按资料类型筛选，服务端分页前过滤；非法值返回 `400 VALIDATION_ERROR` |
| `page` | query | integer | 否 | 最小 1，默认 1 | 页码 |
| `pageSize` | query | integer | 否 | 1-100，默认 20 | 页面大小 |

请求体、请求 Cookie 和幂等键：不适用。请求头需要 `Authorization: Bearer <ACCESS_TOKEN>` 和 `Accept: application/json`。

成功返回 `200`，`data` 为 `{ items, page, pageSize, total, totalPages }`。列表项包含 `id`、`projectId`、`title`、`groupName`、`tags`、`status`、`aiSearchable`、`currentVersion`、`version` 和 `updatedAt`。

典型错误为 `401 UNAUTHORIZED`、`404 NOT_FOUND`、`400 VALIDATION_ERROR` 和 `500 INTERNAL_ERROR`。

```bash
curl 'https://api.example.com/api/v1/projects/<PROJECT_ID>/materials?page=1&pageSize=20' \
  -H 'Authorization: Bearer <ACCESS_TOKEN>' -H 'Accept: application/json'
```

## 3. 创建 Markdown 资料

```http
POST /api/v1/projects/{projectId}/materials
Content-Type: application/json
```

请求体：`title` 必填且最长 160 字符，`content` 最长 200000 字符，`groupName` 最长 128 字符，`tags` 最多 16 个且每个最长 64 字符，`aiSearchable` 默认 `true`。

```json
{"title":"退款规则","content":"# 退款规则\n\n订单已支付后允许退款。","groupName":"订单","tags":["需求","退款"],"aiSearchable":true}
```

创建成功返回 `201`，响应 `data` 为资料详情，包含正文和 `version`。同一项目同一分组内标题重复返回 `409 PROJECT_MATERIAL_TITLE_CONFLICT`。请求体中的版本字段不适用。

## 4. 上传资料文件

```http
POST /api/v1/projects/{projectId}/materials
Content-Type: multipart/form-data
```

表单字段 `file` 必填，最大 10000000 字节。Markdown/TXT 和 `text/*` 文件会读取为 UTF-8 正文并支持在线编辑；PDF、图片、Office 文档与压缩包等非文本资料会作为附件保存，原文件不直接修改正文。前端支持在右侧抽屉本地解析预览 PDF（`pdfjs-dist`）、`.docx`（`mammoth` 转 HTML 并清洗标签/链接/图片）、`.xlsx`/`.xls`/`.csv`（`xlsx` 工作表与公式只读预览）和常见图片；旧版 `.doc` 及其他二进制格式提供明确不支持提示与原文件下载入口。`groupName` 和逗号分隔的 `tags` 可选。文件名去掉扩展名后作为标题。请求 Cookie 和幂等键不适用。

```bash
curl -X POST 'https://api.example.com/api/v1/projects/<PROJECT_ID>/materials' \
  -H 'Authorization: Bearer <ACCESS_TOKEN>' \
  -F 'file=@refund.md' -F 'groupName=订单' -F 'tags=需求,退款'
```

成功返回 `201`。空文件、大小超限或读取失败返回 `400 PROJECT_MATERIAL_UPLOAD_INVALID`，同名返回 `409 PROJECT_MATERIAL_TITLE_CONFLICT`。

## 5. 读取资料详情

```http
GET /api/v1/projects/{projectId}/materials/{materialId}
```

路径参数均必填 UUID，响应 `200` 返回资料详情和正文。该请求只读幂等。跨项目或不存在的资料统一返回 `404 NOT_FOUND`，不泄露标题、正文或存储路径。

## 6. 更新资料

```http
PUT /api/v1/projects/{projectId}/materials/{materialId}
Content-Type: application/json
```

请求体字段与创建相同，另需 `version`，它必须等于最近一次响应中的乐观锁版本。更新标题、正文、分组或标签会生成新的 `currentVersion` 和历史快照。

```json
{"title":"退款规则 V2","content":"## 退款条件\n\n未结算订单可以退款。","groupName":"订单","tags":["技术方案"],"version":0,"aiSearchable":true}
```

成功返回 `200`。旧版本返回 `409 PROJECT_MATERIAL_VERSION_CONFLICT`，同名返回 `409 PROJECT_MATERIAL_TITLE_CONFLICT`。失败时服务端不改变资料，客户端应保留当前草稿并重新载入或重试。

## 7. 下载资料原文件

```http
GET /api/v1/projects/{projectId}/materials/{materialId}/download
```

返回原始上传字节并设置 `Content-Disposition: attachment`。在线创建的 Markdown 资料按 `{title}.md` 下载；跨项目或不存在的资料统一返回 `404 NOT_FOUND`。前端在线预览通过带 Bearer 凭证的 `fetch` 获取 `Blob` 后在浏览器本地解析，不会因响应头的 `attachment` 触发页面跳转或强制下载。

## 8. 废弃资料

```http
POST /api/v1/projects/{projectId}/materials/{materialId}/deprecate?version=0
```

需要项目写权限和当前 `version`。成功返回 `200`，状态变为 `DEPRECATED`。版本过期返回 `409 PROJECT_MATERIAL_VERSION_CONFLICT`，项目归档返回 `409 PROJECT_ARCHIVED`。

## 9. 恢复资料

```http
POST /api/v1/projects/{projectId}/materials/{materialId}/restore?version=1
```

需要项目写权限和当前 `version`。成功返回 `200`，状态变为 `ACTIVE`，资料重新出现在默认列表和搜索结果中。

## 10. AI 受控资料搜索

```http
GET /api/v1/projects/{projectId}/materials/ai-search?keyword=接口&groupName=技术资料&tags=API&page=1&pageSize=10
```

只返回 `ACTIVE` 且 `aiSearchable=true` 的资料。调用者仍必须是项目所有者或平台管理员；关键词、分组和标签在数据库分页前执行，搜索结果包含标题、分组、标签、状态、版本和有限长度 `snippet`，不直接返回正文。

`pageSize` 限制为 1-20，`tags` 可重复传递。跨项目、不可见项目或不存在项目统一返回 `404 NOT_FOUND`。该接口用于 Runtime/会话工具在项目范围内选择上下文来源。

## 11. AI 受控资料读取

```http
GET /api/v1/projects/{projectId}/materials/ai-read/{materialId}
```

只有正常状态且允许 AI 读取的资料可以返回正文。已废弃资料或关闭 `aiSearchable` 的资料返回 `409 PROJECT_MATERIAL_INVALID_STATE`；返回内容包含 `projectId`、标题、分组、标签、版本和正文，便于 Runtime 记录来源。

## 12. 响应与错误示例

成功响应示例：

```json
{"data":{"id":"<MATERIAL_ID>","projectId":"<PROJECT_ID>","title":"退款规则","content":"# 退款规则","groupName":"订单","tags":["需求"],"status":"ACTIVE","aiSearchable":true,"currentVersion":1,"version":0,"updatedAt":"2026-12-24T10:00:00Z"}}
```

项目资料错误响应由平台统一异常处理器返回 `code`、`message`、`details` 和 `traceId`。资料模块使用 `NOT_FOUND`、`PROJECT_ARCHIVED`、`PROJECT_MATERIAL_TITLE_CONFLICT`、`PROJECT_MATERIAL_VERSION_CONFLICT`、`PROJECT_MATERIAL_INVALID_STATE`、`PROJECT_MATERIAL_UPLOAD_INVALID` 和通用校验/认证错误码。响应 Cookie：不适用。
