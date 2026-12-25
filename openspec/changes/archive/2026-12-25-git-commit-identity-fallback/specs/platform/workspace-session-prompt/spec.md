# Spec Delta

## ADDED Requirements

### Requirement: Workspace sessions state the enforced Git commit identity

系统 SHALL 在工作区会话的受平台控制系统提示词中说明当前解析出的 Git 提交人身份和回退规则，并要求所有 Git 提交使用该身份；用户补充提示词不得覆盖该规则。

#### Scenario: Session has a resolved identity
- **WHEN** 工作区会话创建或恢复时已解析出 Git name 和 Git email
- **THEN** 内置提示词说明提交必须使用该 name/email，且用户补充内容不能覆盖该要求

#### Scenario: Session lacks a resolved identity
- **WHEN** 工作区会话没有完整的 Git name/email
- **THEN** 会话创建或提交操作返回可恢复的身份配置错误，不静默使用服务器全局身份
