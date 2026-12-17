# Spec Delta

## MODIFIED Requirements

### Requirement: Login creates short and long credentials

系统 SHALL 在验证码、用户名和密码加密载荷均通过后创建短期 Access Token 与长期 Refresh Token，并返回当前用户摘要；凭证原文不得写入服务端持久化存储或日志，密码明文和应用层密文也不得写入日志或审计详情。

#### Scenario: Successful login is auditable

- **WHEN** 启用用户提交有效登录信息并创建会话
- **THEN** 系统在返回凭证的同时保存成功登录事件，记录账号、IP 和操作者信息，不记录密码、密码密文或凭证原文

#### Scenario: Successful login creates a session

- **WHEN** 启用用户提交有效用户名、密码加密载荷和验证码
- **THEN** 系统返回 Access Token 和过期信息，并通过受保护 Cookie 设置 Refresh Token

#### Scenario: Failed login is auditable

- **WHEN** 验证码、用户名、密码载荷、账号状态或限流校验失败
- **THEN** 系统不创建可用会话，但保存失败登录事件和安全原因，且不记录密码或密文

#### Scenario: Failed login does not create a session

- **WHEN** 用户提交错误的验证码、用户名、密码载荷或账号状态不允许登录
- **THEN** 系统不创建可用会话，并返回对应的安全错误结构

#### Scenario: Failed encrypted password login does not create a session

- **WHEN** 用户提交无效、过期、重复或无法解密的密码载荷
- **THEN** 系统不创建可用会话，并返回对应的稳定密码安全错误
