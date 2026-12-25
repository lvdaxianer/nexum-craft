# identity/user-auth Specification

## Purpose
为单公司私有化平台提供无公开注册入口的身份认证与用户生命周期边界，确保只有管理员创建的有效用户才能访问平台及后续项目、工作区和 Agent 能力。

## Requirements

### Requirement: Platform login is administrator-provisioned

系统 SHALL 仅允许已由管理员创建且处于启用状态的用户登录，不得提供公开注册或自助创建平台账号的接口；登录还必须通过一次性验证码校验。开发环境启动时，系统 SHALL 按开发认证配置维护预置管理员的可登录密码，生产环境 SHALL 不因应用重启自动覆盖既有管理员密码。

#### Scenario: Enabled user logs in successfully
- **WHEN** 用户提交有效的用户名、密码和未消费验证码
- **THEN** 系统返回短期访问凭证、过期信息和当前用户摘要，并设置长期刷新凭证，且不返回密码或密码摘要

#### Scenario: Unknown or invalid credentials are rejected
- **WHEN** 用户名不存在或密码不正确
- **THEN** 系统返回统一的认证失败错误，不泄露用户名是否存在，也不创建会话

#### Scenario: Invalid captcha is rejected
- **WHEN** 用户提交无效、过期或已消费验证码
- **THEN** 系统拒绝登录，不执行密码认证并返回稳定的验证码错误

#### Scenario: Disabled user cannot log in
- **WHEN** 已被管理员禁用的用户提交正确密码和有效验证码
- **THEN** 系统拒绝登录并返回统一的账号不可用错误

#### Scenario: Existing development admin follows configured password
- **WHEN** 开发环境启动时平台内已存在预置管理员，且管理员密码同步已启用
- **THEN** 系统仅更新该管理员的密码摘要为当前开发配置密码，并保留用户名、状态和角色关系

#### Scenario: Existing admin is not overwritten outside development synchronization
- **WHEN** 应用启动时平台内已存在预置管理员，且管理员密码同步未启用
- **THEN** 系统保留既有密码摘要，不因启动配置变化自动修改该账号

### Requirement: Authenticated requests carry a revocable session

系统 SHALL 使用短期 Bearer Access Token 建立当前用户上下文，并使用长期 Refresh Token 刷新访问凭证；系统必须支持退出撤销整条会话，失效凭证不得访问受保护资源。当前用户摘要 SHALL 包含用户管理邮箱，供 Git 提交身份回退使用，但不得包含密码、令牌或密钥。

#### Scenario: Authenticated user reads current identity
- **WHEN** 请求携带有效 Access Token 调用当前用户接口
- **THEN** 系统返回用户、部门、角色和用户管理邮箱摘要

#### Scenario: User refreshes an expired access credential
- **WHEN** 客户端携带有效 Refresh Token 调用刷新接口
- **THEN** 系统返回新的 Access Token，并轮换 Refresh Token，旧 Refresh Token 不能再次使用

#### Scenario: User logs out
- **WHEN** 用户携带有效 Access Token 调用退出接口
- **THEN** 系统撤销当前会话、清理刷新凭证并返回成功结果，原有双 Token 均不能继续使用

#### Scenario: Missing or expired credential is rejected
- **WHEN** 请求未携带凭证，或凭证已过期、已撤销或已轮换
- **THEN** 系统返回稳定的未认证错误结构并拒绝业务处理

### Requirement: Administrator can provision users

系统 SHALL 允许具备用户管理权限的管理员创建、禁用和重新启用平台用户，并在服务端统一校验用户名、密码复杂度、部门和角色等输入。

#### Scenario: Administrator creates a user
- **WHEN** 管理员提交唯一用户名、满足密码策略的初始密码、有效部门和角色
- **THEN** 系统创建启用用户并返回用户摘要，密码只以不可逆摘要形式保存

#### Scenario: Weak password is rejected
- **WHEN** 管理员提交长度不足、字符类别不足、包含用户名或命中常见弱密码的密码
- **THEN** 系统返回密码策略错误且不创建或修改用户数据

#### Scenario: Duplicate username is rejected safely
- **WHEN** 管理员提交已存在的用户名或并发请求创建相同用户名
- **THEN** 系统返回冲突错误且最多保留一条用户记录

#### Scenario: Non-administrator attempts provisioning
- **WHEN** 普通用户调用用户创建或状态变更接口
- **THEN** 系统返回无权限错误且不改变任何用户数据
