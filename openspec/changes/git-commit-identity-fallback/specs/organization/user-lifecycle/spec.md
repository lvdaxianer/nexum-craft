# Spec Delta

## MODIFIED Requirements

### Requirement: 用户可以被编辑

已认证且拥有组织管理权限的管理员 MUST 能通过用户编辑接口修改展示名、邮箱、部门、角色和可选密码；登录名 MUST 保持不可修改。邮箱必须通过服务端格式和长度校验；部门和角色必须属于当前平台，否则返回资源不存在错误。

#### Scenario: 编辑普通用户

- **WHEN** 管理员提交合法的展示名、邮箱、部门、角色和可选密码
- **THEN** 系统更新用户资料并返回新的用户摘要
- **AND** 用户名保持原值

#### Scenario: Reject a missing or invalid email

- **WHEN** 管理员提交空白或格式非法的邮箱
- **THEN** 系统返回字段级校验错误且用户资料不发生变化

#### Scenario: 编辑跨平台资源

- **WHEN** 管理员提交不属于当前平台的部门或角色
- **THEN** 系统返回 `NOT_FOUND`
- **AND** 用户资料不发生变化
