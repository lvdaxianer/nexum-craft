# platform/audit-log-taxonomy Specification

## Purpose
为平台管理员提供稳定分类、可读语义和安全边界明确的审计事件，覆盖登录安全事件与平台业务操作。

## Requirements

### Requirement: 审计事件具有稳定分类和中文语义

系统 MUST 将审计事件区分为登录日志和操作日志，并为动作、对象类型、操作者账号和结果提供后端统一的可读语义；前端不得依赖业务编码自行翻译。

#### Scenario: Operation event is readable

- **WHEN** 已认证用户完成工作区、项目、组织或资源操作
- **THEN** 系统保存 `OPERATION` 类型、稳定动作编码、中文动作、中文对象类型、操作者账号快照和对象标识，查询响应可直接展示

#### Scenario: Login failure is audited

- **WHEN** 用户登录失败、会话刷新失败、退出或登录限流
- **THEN** 系统保存 `LOGIN` 类型、账号快照、客户端 IP、结果和安全原因，即使没有有效用户会话也不丢失事件

#### Scenario: Historical actor account is recoverable

- **WHEN** 历史审计记录没有账号快照但关联了同一平台内仍存在的用户
- **THEN** 系统补齐该用户的登录名；无法关联用户的匿名或系统事件继续使用未知账号语义

#### Scenario: Sensitive credentials are excluded

- **WHEN** 系统写入任一审计事件
- **THEN** 密码、Access Token、Refresh Token、Cookie、密钥和原始请求体不得写入审计记录
