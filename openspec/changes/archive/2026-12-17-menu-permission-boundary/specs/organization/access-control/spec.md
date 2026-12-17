# Spec Delta

## MODIFIED Requirements

### Requirement: Roles grant explicit permissions

系统 SHALL 将角色与菜单及功能权限关联，并仅允许具备权限管理能力且拥有对应管理菜单权限的管理员读取完整权限目录、分配角色或修改角色权限。

#### Scenario: Administrator assigns a role
- **WHEN** 管理员向有效用户分配有效角色
- **THEN** 系统保存唯一的用户角色关系并返回更新后的用户角色摘要

#### Scenario: Repeated role assignment is idempotent
- **WHEN** 管理员重复提交同一用户与角色的分配请求
- **THEN** 系统返回相同业务结果且不产生重复关系记录

#### Scenario: Ordinary user changes permissions
- **WHEN** 不具备权限管理能力或角色管理菜单权限的用户提交角色或权限变更请求
- **THEN** 系统返回无权限错误且不改变授权数据

#### Scenario: Role without menu permission cannot read the protected directory
- **WHEN** 角色未配置目标组织子菜单权限但请求该菜单对应的组织接口
- **THEN** 系统在业务处理前返回 `403`
