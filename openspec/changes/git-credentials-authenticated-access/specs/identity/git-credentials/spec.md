# Spec Delta

## MODIFIED Requirements

### Requirement: Users manage only their own Git credentials

系统 SHALL 允许任何已登录用户创建、查看、修改、启用、停用和删除归属于自己的 Git 凭据；这些个人账号能力 SHALL 不要求平台菜单权限或组织管理权限；每次操作 SHALL 同时校验平台和用户边界。

#### Scenario: Create a personal SSH credential
- **WHEN** 用户提交 Git 地址前缀、SSH 账号、私钥和可选 Passphrase
- **THEN** 系统保存一条仅属于当前用户的启用凭据，并返回不含私钥或 Passphrase 的摘要

#### Scenario: Authenticated user without menu permission manages credentials
- **WHEN** 已登录用户没有任何平台菜单权限，但访问自己的 Git 凭据接口
- **THEN** 系统允许其查询和管理自己的凭据，不返回“无权限”错误

#### Scenario: Reject access to another user's credential
- **WHEN** 用户使用其他用户的凭据标识读取或变更凭据
- **THEN** 系统返回稳定的未找到或无权限错误，且不返回凭据内容

#### Scenario: Require authentication for personal credentials
- **WHEN** 未登录请求访问 Git 凭据接口
- **THEN** 系统拒绝请求并返回未认证错误
