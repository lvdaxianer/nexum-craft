# Spec Delta

## ADDED Requirements

### Requirement: Organization resource identifiers are UUID strings

系统 SHALL 使用 UUID 字符串标识部门、用户、角色、权限及用户角色和角色权限关系，同时继续强制当前平台和组织范围。

#### Scenario: Organization response exposes UUID identifiers

- **WHEN** 管理员查询部门、用户或角色列表
- **THEN** 每个资源的 `id`、父部门 ID、部门 ID、角色 ID 和权限 ID 均为合法 UUID 字符串

#### Scenario: Organization command accepts UUID references

- **WHEN** 管理员使用 UUID 创建用户、分配角色或更新角色权限
- **THEN** 系统校验引用属于当前平台后完成写入，并返回 UUID 形式的结果

#### Scenario: Numeric organization IDs are rejected

- **WHEN** 客户端提交旧的数值部门、用户、角色或权限 ID
- **THEN** 系统返回参数错误且不改变组织数据
