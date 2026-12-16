# Spec Delta

## MODIFIED Requirements

### Requirement: Login creates short and long credentials

系统 SHALL 在验证码、用户名和密码均通过后创建短期 Access Token 与长期 Refresh Token，并返回当前用户摘要；凭证原文不得写入服务端持久化存储或日志。认证成功、失败、限流和会话轮换事件 MUST 写入 `LOGIN` 审计日志，但不得写入凭证原文。

#### Scenario: Successful login is auditable

- **WHEN** 启用用户提交有效登录信息并创建会话
- **THEN** 系统在返回凭证的同时保存成功登录事件，记录账号、IP 和操作者信息，不记录凭证

#### Scenario: Successful login creates a session

- **WHEN** 启用用户提交有效登录信息
- **THEN** 系统返回 Access Token 和过期信息，并通过受保护 Cookie 设置 Refresh Token

#### Scenario: Failed login is auditable

- **WHEN** 验证码、用户名、密码、账号状态或限流校验失败
- **THEN** 系统不创建可用会话，但保存失败登录事件和安全原因

#### Scenario: Failed login does not create a session

- **WHEN** 验证码、用户名、密码或账号状态校验失败
- **THEN** 系统不创建可用会话，并返回对应的安全错误结构
