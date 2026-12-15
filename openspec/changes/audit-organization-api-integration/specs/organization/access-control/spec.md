# Spec Delta

## MODIFIED Requirements

### Requirement: Departments form a bounded hierarchy

系统 SHALL 返回当前平台范围内的多级部门树，并校验部门名称、父部门和组织归属，禁止形成循环或跨平台引用；已逻辑删除的部门默认不可见且不可作为新关系的父部门。

#### Scenario: User reads department tree
- **WHEN** 已认证用户请求部门列表
- **THEN** 系统返回当前平台范围内的分页部门数据及稳定的部门标识

#### Scenario: Invalid department parent is rejected
- **WHEN** 管理员创建或调整部门时提交不存在、跨平台、已删除或会形成循环的父部门
- **THEN** 系统返回参数或冲突错误且不改变部门层级

#### Scenario: Deleted department is excluded
- **WHEN** 查询默认活动部门树
- **THEN** 系统不返回已逻辑删除部门，也不把它们计入新建或调整部门的可选父节点

### Requirement: Organization lists are paginated and scoped

系统 SHALL 对用户和角色列表提供有界分页，并在服务端强制应用当前平台与组织范围，客户端不得通过查询参数越权读取其他范围的数据；默认目录不得返回已逻辑删除的组织资源。

#### Scenario: User queries a department page
- **WHEN** 已认证用户提交有效部门标识、页码和页大小
- **THEN** 系统返回稳定的 `items`、`page`、`pageSize`、`total` 和 `totalPages` 字段

#### Scenario: Invalid pagination is rejected
- **WHEN** 请求使用零页码、负页大小或超过服务端上限的页大小
- **THEN** 系统返回字段级校验错误，不执行无界查询

#### Scenario: Cross-scope query is denied
- **WHEN** 用户尝试通过部门或角色标识读取不属于当前平台范围的数据
- **THEN** 系统返回无权限或资源不存在错误，不泄露目标资源是否存在

### Requirement: Roles grant explicit permissions

系统 SHALL 将角色与权限关联，并仅允许具备权限管理能力的管理员读取完整权限目录、分配角色或修改角色权限；已逻辑删除或内置保护角色不得被非法重新授权或删除。

#### Scenario: Administrator assigns a role
- **WHEN** 管理员向有效用户分配有效角色
- **THEN** 系统保存唯一的用户角色关系并返回更新后的用户角色摘要

#### Scenario: Repeated role assignment is idempotent
- **WHEN** 管理员重复提交同一用户与角色的分配请求
- **THEN** 系统返回相同业务结果且不产生重复关系记录

#### Scenario: Ordinary user changes permissions
- **WHEN** 不具备权限管理能力的用户提交角色或权限变更请求
- **THEN** 系统返回无权限错误且不改变授权数据

### Requirement: User status changes are auditable and safe

系统 SHALL 允许具备用户管理权限的管理员启用或禁用用户，并拒绝非法状态转换；状态变更必须产生可追踪的操作记录，并且用户和角色关系在逻辑删除场景下保持可恢复的历史一致性。

#### Scenario: Administrator disables a user
- **WHEN** 管理员将启用用户切换为禁用状态
- **THEN** 系统保存状态变更、记录操作者与目标，并使目标用户后续受保护请求失效

#### Scenario: Administrator repeats the same status change
- **WHEN** 管理员重复提交已生效的状态变更
- **THEN** 系统返回幂等成功结果且不重复产生业务状态

#### Scenario: Deleted organization resources retain history
- **WHEN** 管理员逻辑删除部门或角色
- **THEN** 系统保留历史用户归属、授权关系和审计记录，默认活动查询排除已删除资源
