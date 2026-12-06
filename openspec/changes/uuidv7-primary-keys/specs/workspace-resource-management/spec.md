# Spec Delta

## ADDED Requirements

### Requirement: Workspace resource identifiers are UUID strings

系统 SHALL 使用 UUID 字符串标识项目、工作区、工作区任务和快照，并在每次资源操作中校验引用属于当前平台及目标项目/工作区。

#### Scenario: Workspace response exposes UUID references

- **WHEN** 用户创建、查询或克隆工作区
- **THEN** 工作区 ID、项目 ID以及后续任务和快照 ID 均以 UUID 字符串返回

#### Scenario: Workspace operations accept UUID paths

- **WHEN** 用户使用合法项目、工作区、任务或快照 UUID 调用操作接口
- **THEN** 系统完成对应操作并保持原有状态转换和路径边界校验

#### Scenario: Legacy numeric workspace IDs are rejected

- **WHEN** 客户端使用旧的数值项目或工作区 ID 调用接口
- **THEN** 系统返回参数错误且不创建、修改或删除文件资源
