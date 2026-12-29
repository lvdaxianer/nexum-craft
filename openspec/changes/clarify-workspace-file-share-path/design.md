# Design

## Context

当前发布链路由 Runtime Tool 提交工作区相对路径，Spring Backend 根据已登记的会话工作区物理根目录读取文件并保存快照。Tool 的参数说明过于简略，且快速会话创建时 Runtime provisioner 修改了工作区实体的路径后没有再次持久化，导致分享服务从数据库读取到 `_pending/...` 路径。

## Goals / Non-Goals

**Goals:**

- 把 `filePath` 固定为当前会话工作区根目录下的规范化相对文件路径。
- 在 Tool schema 中加入可执行的正确/错误示例和文件边界说明。
- 在快速会话 Runtime provision 成功后持久化真实工作区路径。
- 区分“工作区根不可用”和“文件路径/文件内容无效”。

**Non-Goals:**

- 不改变公开链接、共享列表、懒加载或撤销接口。
- 不让模型传入物理路径、工作区 ID 或会话 ID 来选择文件。
- 不把文件内容改成通过模型参数直接上传；当前版本仍由 Backend 从已绑定工作区快照文件。

## Decisions

### 1. 使用工作区相对路径作为唯一 Tool 输入

Tool 描述明确要求 `artifacts/a.md` 这类路径，拒绝绝对路径、`_sessions/<sessionId>/...` 和目录。参数仍保持 `filePath`，以兼容现有调用记录和 API。

相比让模型传物理路径，这种方式不会泄露服务器路径，也能保持快速会话与项目会话使用同一契约。相比传文件内容，本次改动不扩大请求体和协议边界。

### 2. 在会话创建的 I/O 边界保存 provision 后的工作区路径

Runtime provisioning 完成后立即调用工作区仓储的 `saveAndFlush`，再保存会话元数据。这样数据库中的 `rootPath` 与 Runtime 实际使用的目录一致；Runtime 失败时仍走现有补偿删除路径。

### 3. 为工作区根不可用建立独立稳定错误

快照服务解析工作区根失败时返回 `ARTICLE_SHARE_WORKSPACE_UNAVAILABLE`；相对路径越界仍返回 `ARTICLE_SHARE_PATH_INVALID`，文件内容/大小/目录问题仍返回 `ARTICLE_SHARE_CONTENT_INVALID`。错误响应不包含物理路径、Token 或堆栈。

对历史快速会话，如果数据库仍是 `_pending/...`，只在平台按会话工作区 ID 推导出的受控 `_sessions/<workspaceId>` 目录真实存在时兼容读取；不会从任意路径或模型参数猜测根目录。

## Risks / Trade-offs

- [Risk] 已创建但根路径未持久化的历史会话仍可能无法分享 → 通过新错误码明确暴露，并要求重新创建会话或执行后续数据修复；不自动猜测物理路径。
- [Risk] 额外的 `saveAndFlush` 增加一次短数据库写入 → 保持 Runtime 调用不在长事务内，确保路径在发布前持久化。
- [Risk] Tool 描述不能替代服务端安全校验 → Backend 继续执行根目录、路径穿越、软链接、文件类型和大小校验。

## Migration Plan

1. 部署 Runtime Tool 描述、Backend 错误码和会话工作区路径持久化修复。
2. 重启 Backend 和 Runtime，使两端使用同一版本和同一服务间 Token。
3. 新创建的会话验证 `artifacts/a.md` 可发布；可恢复的旧 `_pending` 会话直接使用受控目录，无法恢复的会话返回独立错误。

## Open Questions

无。
