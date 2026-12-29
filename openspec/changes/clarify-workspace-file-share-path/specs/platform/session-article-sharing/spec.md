# Spec Delta

## MODIFIED Requirements

### Requirement: Publishing reads only a safe workspace-relative Markdown file

发布 SHALL 只接受当前会话工作区根目录下的规范化相对文件路径和有界文件大小；系统 SHALL 拒绝绝对路径、路径穿越、越过工作区根的链接路径、目录、不可读文件和超限内容。Tool SHALL 明确告知 Agent 路径基准和有效示例。

#### Scenario: Valid workspace file is snapshotted
- **WHEN** 发布工具提交当前会话工作区根目录下的 `artifacts/a.md`、`notes/readme.txt`、`reports/budget.xlsx` 或 `docs/manual.pdf`，且文件满足大小限制
- **THEN** 系统保存发布时的不可变内容快照、路径、文件名、类型、大小和预览模式，并返回共享地址

#### Scenario: Path traversal is rejected
- **WHEN** 发布工具提交包含 `../`、绝对前缀、会话 ID 前缀或规范化后位于工作区外的路径
- **THEN** 系统返回稳定的路径校验错误，不读取文件、不创建记录

#### Scenario: Directory is rejected as a file
- **WHEN** 发布工具提交 `artifacts` 或其他目录路径
- **THEN** 系统返回稳定的内容校验错误，不创建共享记录

#### Scenario: Session workspace root is unavailable
- **WHEN** 当前会话已绑定的工作区根目录不存在、不可读，且无法按受控会话目录规则恢复未持久化的旧路径
- **THEN** 系统返回独立的工作区不可用错误，而不是把问题伪装成用户文件路径错误

#### Scenario: Legacy pending workspace is recoverable
- **WHEN** 旧会话记录仍保存 `_pending/...`，但按平台受控规则生成的 `_sessions/<workspaceId>` 目录真实存在
- **THEN** 系统使用该受控目录读取文件，不接受任意数据库路径或模型提供的物理路径

#### Scenario: Unsupported or oversized file is rejected
- **WHEN** 发布工具提交不可读文件、越过工作区边界的软链接或超过服务端上限的文件
- **THEN** 系统返回稳定的内容校验错误，不创建部分共享记录

## ADDED Requirements

### Requirement: Publish tool exposes an explicit path contract

发布 Tool 的参数描述 SHALL 说明 `filePath` 是当前会话工作区根目录下的相对文件路径，并给出正确和错误示例；Tool 不得把工作区物理路径、会话 ID 前缀或目录路径当作有效文件路径。

#### Scenario: Agent receives the canonical path guidance
- **WHEN** 模型读取发布 Tool 定义
- **THEN** 定义明确说明 `artifacts/a.md` 是有效写法，`/absolute/path/a.md`、`_sessions/<sessionId>/artifacts/a.md` 和 `artifacts/` 不是有效写法

#### Scenario: Tool submits only the canonical relative path
- **WHEN** 模型按 Tool 契约提交 `artifacts/a.md`
- **THEN** Runtime 向平台提交同一个工作区相对路径，不把 Runtime 进程当前目录或物理工作区路径拼入参数
