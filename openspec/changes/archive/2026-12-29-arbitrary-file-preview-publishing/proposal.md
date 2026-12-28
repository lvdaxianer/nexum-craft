# Proposal

## Why

当前共享发布链路把工作区文件错误地限制为 Markdown，导致 Agent 生成的
`txt`、代码、配置、PDF、Word、XLSX 等文件无法通过同一个分享地址使用。
用户需要的是“显式要求分享后发布任意工作区文件”：可识别的非二进制文件在线预览，
二进制文件显示文件名并可下载，同时所有类型都保留可下载能力。

## What Changes

- 将 Runtime 发布工具从“Markdown 文章发布”扩展为“任意工作区文件发布”。
- 保持相对路径、路径穿越、软链接越界、文件大小、权限和显式用户意图校验。
- 为快照记录保存文件名、媒体类型、文件类别和内容；不再只接受 `.md/.markdown`。
- Markdown、纯文本、PDF、Word、XLSX 等可识别类型在公开页提供在线预览，并统一提供下载。
- 其他二进制类型在公开页展示文件名、类型和大小，并提供下载。
- 保持现有分享记录的会话/工作区权限、幂等、撤销、过期和懒加载列表行为。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/session-article-sharing`: 将安全发布对象从 Markdown 文件扩展为任意工作区文件，增加预览模式、下载能力和二进制文件降级展示。

## Impact

- Runtime：发布工具 schema、描述、输入校验和返回结果。
- Backend：工作区文件快照服务、分享实体/迁移、公开读取接口和内容响应。
- Frontend：公开分享页按文件类别渲染预览、下载和二进制空预览状态。
- Tests：Runtime、Spring 服务/Controller、公开页面和 OpenSpec 验证。
- 不新增外部依赖；文件快照继续受大小上限和会话工作区边界约束。
