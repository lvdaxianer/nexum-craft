# identity/auth-session Specification

## Purpose
为私有化平台提供可撤销、可轮换且可诊断的登录会话能力，覆盖验证码、短期访问凭证、长期刷新凭证和退出登录，保障浏览器端会话在刷新、过期和异常场景下保持安全一致。

## Requirements

### Requirement: Login captcha is one-time and bounded

系统 SHALL 提供短时有效的一次性验证码，并在登录成功或达到失败次数上限后消费验证码。

#### Scenario: Client obtains a captcha
- **WHEN** 客户端请求验证码接口
- **THEN** 系统返回不包含答案的 `captchaId`、可展示验证码内容和过期时间

#### Scenario: Captcha is accepted once
- **WHEN** 用户提交未过期且匹配的 `captchaId` 和验证码
- **THEN** 系统允许继续进行密码认证，并使该验证码不能再次使用

#### Scenario: Invalid or expired captcha is rejected
- **WHEN** 用户提交错误、已过期或已消费的验证码
- **THEN** 系统拒绝登录并返回稳定的验证码错误，不执行用户密码认证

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

### Requirement: Refresh rotates the long credential

系统 SHALL 只允许有效 Refresh Token 刷新会话，并在每次刷新时轮换 Access Token 和 Refresh Token，使旧 Refresh Token 立即失效。

#### Scenario: Valid refresh succeeds
- **WHEN** 客户端提交有效 Refresh Token
- **THEN** 系统返回新的 Access Token 并轮换 Refresh Token Cookie

#### Scenario: Replayed refresh token is rejected
- **WHEN** 客户端重复使用已轮换或已撤销的 Refresh Token
- **THEN** 系统拒绝刷新并撤销关联会话

### Requirement: Logout revokes the current session

系统 SHALL 通过退出接口撤销当前会话的 Access Token 和 Refresh Token，并清理 Refresh Token Cookie。

#### Scenario: User logs out successfully
- **WHEN** 客户端携带有效 Access Token 退出登录
- **THEN** 系统撤销当前会话、清理 Refresh Token Cookie，并返回无正文成功响应

#### Scenario: Revoked session cannot refresh or access APIs
- **WHEN** 客户端在退出后继续使用任一旧凭证
- **THEN** 系统拒绝访问受保护接口和刷新接口
