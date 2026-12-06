# Spec Delta

## MODIFIED Requirements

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
