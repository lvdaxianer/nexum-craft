# Article Sharing API

文章分享接口只在用户明确要求“分享、公开、生成链接或发给别人”时调用。Agent 写文件、普通预览、总结或任务完成不会自动创建分享记录。

## 认证与作用域

管理接口需要登录，并且只允许当前用户访问自己拥有的 quick session 或 active workspace。`scopeId` 不接受模型自行指定的其他作用域。

- quick session：`/api/v1/sessions/{sessionId}/article-shares`
- workspace session：`/api/v1/workspaces/{workspaceId}/article-shares`

## 创建分享

```http
POST /api/v1/sessions/{sessionId}/article-shares
Authorization: Bearer <access-token>
Idempotency-Key: <request-key>
Content-Type: application/json

{"sourcePath":"references/design/article.md","title":"可选标题"}
```

workspace session 使用相同请求体，将路径中的 `sessions` 换为 `workspaces`。

服务接受工作区内的任意相对文件，在发布时保存不超过 256000 字节的不可变快照。UTF-8 文本直接保存，其他文件以 Base64 保存；系统同时记录文件名、媒体类型、大小和预览模式（`MARKDOWN`、`TEXT`、`PDF`、`DOCX`、`XLSX`、`IMAGE` 或 `BINARY`）。`Idempotency-Key` 必填，重复请求返回同一条分享记录和地址。

成功返回 `201`：

```json
{
  "success": true,
  "data": {
    "id": "018f...",
    "title": "可选标题",
    "sourcePath": "references/design/article.md",
    "publicUrl": "https://example.com/share/articles/<token>",
    "expiresAt": "2027-01-04T00:00:00Z",
    "status": "ACTIVE",
    "createdAt": "2026-12-28T00:00:00Z",
    "revokedAt": null
  }
}
```

公开 token 只出现在创建响应和管理列表生成的 `publicUrl` 中；数据库保存 SHA-256 摘要和服务端密钥加密的 token 密文，不保存 token 明文。

## 查询当前作用域分享列表

```http
GET /api/v1/sessions/{sessionId}/article-shares?page=1&pageSize=20
Authorization: Bearer <access-token>
```

workspace session 使用 `/api/v1/workspaces/{workspaceId}/article-shares`。默认第一页 20 条，`pageSize` 最大 100。前端只在用户打开共享地址抽屉后请求该接口。

响应 `200`：

```json
{
  "success": true,
  "data": {
    "items": [],
    "page": 1,
    "pageSize": 20,
    "total": 0,
    "totalPages": 0,
    "hasNext": false
  }
}
```

## 撤销分享

```http
DELETE /api/v1/sessions/{sessionId}/article-shares/{shareId}
Authorization: Bearer <access-token>
```

workspace session 使用对应的 `/workspaces/{workspaceId}` 路径。撤销是软状态更新；撤销后的公开地址立即不可访问，但记录仍保留在管理列表中。

## 匿名读取公开快照

```http
GET /api/v1/public/article-shares/{token}
```

此接口无需登录，返回公开标题、文件元数据、预览模式、过期时间，以及文本文件的正文快照或二进制文件的下载地址。不会返回工作区物理路径或二进制 Base64 内容：

```json
{
  "success": true,
  "data": {
    "title": "文章标题",
    "content": "# Markdown 正文",
    "expiresAt": "2027-01-04T00:00:00Z",
    "fileName": "article.md",
    "contentType": "text/markdown",
    "previewKind": "MARKDOWN",
    "fileSize": 18,
    "downloadUrl": "https://example.com/api/v1/public/article-shares/<token>/download"
  }
}
```

前端公开页面地址为 `GET /share/articles/{token}`，页面通过上述匿名 API 获取元数据；PDF 使用浏览器内嵌预览，DOCX/XLSX 使用前端安全解析器，图片使用 Blob URL，未知类型显示文件信息并降级为下载。快照不会跟随磁盘文件后续修改。

## 匿名下载公开文件

```http
GET /api/v1/public/article-shares/{token}/download
```

此接口无需登录，且复用公开读取的 token、撤销和过期校验。成功返回 `200` 文件字节，并设置：

- `Content-Type`：发布时识别并保存的媒体类型；未知类型为 `application/octet-stream`。
- `Content-Length`：发布时保存的原始字节数。
- `Content-Disposition: attachment`：经过换行符、斜杠清理的 UTF-8 文件名。
- `Cache-Control: no-store`。

token 无效、已撤销或已过期时返回平台统一错误响应和 `ARTICLE_SHARE_TOKEN_INVALID`，不返回文件字节。

## Runtime 内部发布回调

Runtime 只使用服务端配置的 `NEXUM_PLATFORM_API_URL` 调用内部回调，不把平台地址、权限主体或 scope 交给模型：

```http
POST /api/internal/nexum/article-shares
Authorization: Bearer <runtime-service-token>
X-Nexum-Runtime-Session: <runtime-session-id>
Idempotency-Key: <stable-tool-key>
Content-Type: application/json

{"sourcePath":"references/design/article.md","title":"可选标题"}
```

平台根据 Runtime Session ID 查询 quick session 或 workspace binding，再推导真实 owner 和工作区根目录。回调拒绝未知、归档或失效 Runtime Session；模型不能通过请求体覆盖这些边界。

## 稳定错误

错误响应沿用平台 `ApiResponse` 契约，关键错误码包括：

- `ARTICLE_SHARE_NOT_FOUND`：作用域、分享记录或工作区不存在，或当前用户无权访问。
- `ARTICLE_SHARE_INVALID_STATE`：quick session 已关闭等不可发布状态。
- `ARTICLE_SHARE_PATH_INVALID`：路径越界、绝对路径或符号链接越界。
- `ARTICLE_SHARE_CONTENT_INVALID`：文本文件不是有效 UTF-8、含 NUL 字节、文件不可读或超过快照上限。
- `ARTICLE_SHARE_TOKEN_INVALID`：token 无效、已撤销或已过期。
- `ARTICLE_SHARE_IDEMPOTENCY_CONFLICT`：幂等请求不能安全复用。
