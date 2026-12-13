# Spec Delta

## ADDED Requirements

### Requirement: Platform source tasks are additive to the workspace prompt

系统 SHALL 将 Fork 的 Clone/Checkout 初始任务作为平台控制的会话补充消息注入，并明确目标工作区和选定分支；该消息不得覆盖目录系统提示词或扩大工具权限。

#### Scenario: Inject a branch-aware source task
- **WHEN** Git Fork 会话完成绑定且存在有效目标分支
- **THEN** 会话收到包含目标分支的来源准备任务，内置目录规则仍优先生效

#### Scenario: Do not inject Git instructions for non-Git workspaces
- **WHEN** 非 Git 工作区会话创建或恢复
- **THEN** 会话不包含 Git Clone/Checkout 初始任务
