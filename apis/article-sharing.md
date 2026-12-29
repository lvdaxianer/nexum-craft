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

服务接受工作区内的任意相对文件，在发布时保存不超过 20971520 字节（20 MiB）的不可变快照。除 PDF、DOCX、XLS/XLSX、图片等已知二进制格式外，文件会按内容尝试文本解码：有效 UTF-8（不含 NUL 字符）文本（含 `pom.xml`、JSON/YAML、代码、配置、CSV 以及 `Dockerfile` 等无扩展名文本）以 UTF-8 字符串直接保存；带 BOM 的 UTF-16 文本以 Base64 保存原始字节并标记为 `TEXT`/`MARKDOWN`；无法解码为文本的字节才归为 `BINARY`。系统同时记录文件名、媒体类型、大小和预览模式（`MARKDOWN`、`TEXT`、`PDF`、`DOCX`、`XLSX`、`IMAGE` 或 `BINARY`），下载接口始终返回原始文件字节。`Idempotency-Key` 必填，重复请求返回同一条分享记录和地址。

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

前端公开页面地址为 `GET /share/articles/{token}`，页面通过上述匿名 API 获取元数据。当 `previewKind` 为 `TEXT` 或 `MARKDOWN` 但 `content` 为 `null`（UTF-16 原始字节以 Base64 存储）时，前端从 `downloadUrl` 同源路径拉取字节并自动按 BOM/UTF-8 解码。不同文件类型的在线预览方式：

- `PDF`：同源拉取字节构造 `application/pdf` Blob URL，浏览器内嵌预览（不受 `Content-Disposition: attachment` 影响），支持新窗口打开。
- `DOCX`：mammoth 转 HTML 并白名单消毒后以纸张排版渲染；旧版 `.doc` 属二进制，提示下载查看。
- `XLSX`（含 `.xls`）：SheetJS 解析，支持多工作表标签切换、行列标头、公式悬停提示与截断提示，缓存原始字节不重复下载。
- `MARKDOWN`：渲染排版结果，支持切换「源码」模式查看原始文本。
- `TEXT`：`.csv` / `.tsv` 支持表格/原文切换（支持引号与换行转义、截断提示）；`pom.xml` 等 XML、JSON（支持一键格式化）、YAML、properties 与代码文件带行号、语法高亮、自动换行开关和复制内容；纯文本 TXT 带行号预览。
- `IMAGE`：Blob URL 自适应预览。
- `BINARY`（压缩包、可执行文件、旧版 `.doc`、不可解码字节等）：展示文件信息并提供下载。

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
