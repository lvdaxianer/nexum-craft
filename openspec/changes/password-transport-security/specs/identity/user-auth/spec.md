# Spec Delta

## MODIFIED Requirements

### Requirement: Platform login is administrator-provisioned

系统 SHALL 仅允许已由管理员创建且处于启用状态的用户登录，不得提供公开注册或自助创建平台账号的接口；登录还必须通过一次性验证码校验，并且密码必须以有效的应用层加密载荷提交。开发环境启动时，系统 SHALL 按开发认证配置维护预置管理员的可登录密码，生产环境 SHALL 不因应用重启自动覆盖既有管理员密码。

#### Scenario: Enabled user logs in successfully

- **WHEN** 用户提交有效用户名、密码加密载荷和未消费验证码
- **THEN** 系统解密并校验密码，返回短期访问凭证、过期信息和当前用户摘要，并设置长期刷新凭证；响应和日志均不返回或记录密码及其密文

#### Scenario: Plaintext login password is rejected

- **WHEN** 用户提交字符串密码而不是密码加密载荷
- **THEN** 系统返回稳定的密码加密错误，不创建会话

#### Scenario: Unknown or invalid credentials are rejected

- **WHEN** 用户名不存在或密码解密后的值不正确
- **THEN** 系统返回统一的认证失败错误，不泄露用户名是否存在，也不创建会话

#### Scenario: Invalid captcha is rejected

- **WHEN** 用户提交无效、过期或已消费验证码
- **THEN** 系统拒绝登录并返回稳定的验证码错误，不执行密码认证

#### Scenario: Disabled user cannot log in

- **WHEN** 已被管理员禁用的用户提交正确密码加密载荷和有效验证码
- **THEN** 系统拒绝登录并返回统一的账号不可用错误

#### Scenario: Existing development admin follows configured password

- **WHEN** 开发环境启动时平台内已存在预置管理员，且管理员密码同步已启用
- **THEN** 系统仅更新该管理员的密码摘要为当前开发配置密码，并保留用户名、状态和角色关系

#### Scenario: Existing admin is not overwritten outside development synchronization

- **WHEN** 应用启动时平台内已存在预置管理员，且管理员密码同步未启用
- **THEN** 系统保留既有密码摘要，不因启动配置变化自动修改该账号

### Requirement: Administrator can provision users

系统 SHALL 允许具备用户管理权限的管理员创建、禁用和重新启用平台用户，并在服务端统一校验用户名、加密密码解密结果、密码复杂度、部门和角色等输入。

#### Scenario: Administrator creates a user

- **WHEN** 管理员提交唯一用户名、满足密码策略的有效密码加密载荷、有效部门和角色
- **THEN** 系统解密密码并创建启用用户，密码只以不可逆摘要形式保存

#### Scenario: Weak or undecryptable password is rejected

- **WHEN** 管理员提交长度不足、字符类别不足、无法解密、过期或重复使用的密码载荷
- **THEN** 系统返回密码策略或密码加密错误且不创建或修改用户数据

#### Scenario: Weak password is rejected

- **WHEN** 管理员提交解密后长度不足、字符类别不足、包含用户名或命中常见弱密码的密码
- **THEN** 系统返回密码策略错误且不创建或修改用户数据

#### Scenario: Duplicate username is rejected safely

- **WHEN** 管理员提交已存在的用户名或并发请求创建相同用户名
- **THEN** 系统返回冲突错误且最多保留一条用户记录

#### Scenario: Non-administrator attempts provisioning

- **WHEN** 普通用户调用用户创建或状态变更接口
- **THEN** 系统返回无权限错误且不改变任何用户数据
