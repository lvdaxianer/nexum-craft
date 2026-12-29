# 工作区文件分享路径契约设计

## 目标

将 `publish_workspace_file_preview` 的 `filePath` 固定为“当前会话工作区根目录下的相对文件路径”，例如 `artifacts/a.md`。模型不需要也不允许知道服务器物理路径、工作区 ID 或 Runtime session ID。

## 关键发现

快速会话创建时，Backend 先保存临时工作区记录，Runtime provisioner 创建真实目录并修改内存实体的 `rootPath`。由于该实体已脱离原短事务，修改没有再次 `saveAndFlush`，数据库仍保留 `_pending/...`。文章分享随后读取这个不存在的根目录，因此任何输入路径都会报 `ARTICLE_SHARE_PATH_INVALID`。

## 设计

1. Tool schema 说明路径基准、有效示例、无效示例、目录不可发布和任意文件类型支持。
2. 会话 provision 成功后立即持久化真实工作区路径，再写入会话记录。
3. 快照服务将工作区根目录不可用映射为独立的 `ARTICLE_SHARE_WORKSPACE_UNAVAILABLE`，避免和用户文件路径混淆。
4. Backend 继续作为安全边界，拒绝绝对路径、路径穿越、越界软链接、目录、不可读文件和超限文件。
5. 对历史 `_pending/...` 记录，仅当受控 `_sessions/<workspaceId>` 目录真实存在时兼容恢复，不接受任意物理路径。

## 验收

- 新会话创建后，数据库中的工作区根目录与 Runtime 实际目录一致。
- Tool 定义包含 `artifacts/a.md`、绝对路径、`_sessions/<sessionId>/...` 和目录示例。
- 新会话和可恢复的旧会话中的文本、Markdown 和二进制文件可按相对路径发布。
- 工作区根目录不可用时返回独立稳定错误码。
