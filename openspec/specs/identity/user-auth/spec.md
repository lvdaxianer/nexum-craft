# identity/user-auth Specification

## Purpose
为单公司私有化平台提供无公开注册入口的身份认证与用户生命周期边界，确保只有管理员创建的有效用户才能访问平台及后续项目、工作区和 Agent 能力。

## Requirements

### Requirement: Platform login is administrator-provisioned

系统 SHALL 仅允许已由管理员创建且处于启用状态的用户登录，不得提供公开注册或自助创建平台账号的接口。

#### Scenario: Enabled user logs in successfully
- **WHEN** 用户提交有效的用户名和密码
- **THEN** 系统返回可用于后续请求的访问凭证和当前用户摘要，且不返回密码或密码摘要

#### Scenario: Unknown or invalid credentials are rejected
- **WHEN** 用户名不存在或密码不正确
- **THEN** 系统返回统一的认证失败错误，不泄露用户名是否存在

#### Scenario: Disabled user cannot log in
- **WHEN** 已被管理员禁用的用户提交正确密码
- **THEN** 系统拒绝登录并返回统一的账号不可用错误

### Requirement: Authenticated requests carry a revocable session

系统 SHALL 使用请求中的 Bearer 访问凭证建立当前用户上下文，并支持退出使当前凭证失效；失效凭证不得访问受保护资源。

#### Scenario: Authenticated user reads current identity
- **WHEN** 请求携带有效访问凭证调用当前用户接口
- **THEN** 系统返回用户、部门和角色摘要

#### Scenario: User logs out
- **WHEN** 用户携带有效访问凭证调用退出接口
- **THEN** 系统使该凭证失效并返回成功结果，重复使用该凭证访问受保护接口时返回未认证错误

#### Scenario: Missing or expired credential is rejected
- **WHEN** 请求未携带凭证或凭证已过期、已撤销
- **THEN** 系统返回稳定的未认证错误结构并拒绝业务处理

### Requirement: Administrator can provision users

系统 SHALL 允许具备用户管理权限的管理员创建、禁用和重新启用平台用户，并在服务端校验用户名、密码、部门和角色等输入。

#### Scenario: Administrator creates a user
- **WHEN** 管理员提交唯一用户名、合规密码、有效部门和角色
- **THEN** 系统创建启用用户并返回用户摘要，密码只以不可逆摘要形式保存

#### Scenario: Duplicate username is rejected safely
- **WHEN** 管理员提交已存在的用户名或并发请求创建相同用户名
- **THEN** 系统返回冲突错误且最多保留一条用户记录

#### Scenario: Non-administrator attempts provisioning
- **WHEN** 普通用户调用用户创建或状态变更接口
- **THEN** 系统返回无权限错误且不改变任何用户数据
