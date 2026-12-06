# Spec Delta

## Purpose

为项目和工作区提供可恢复、可追踪且边界清晰的归档生命周期，使用户能安全冻结资源并从统一入口恢复项目，而不会误修改已归档内容。

## ADDED Requirements

### Requirement: Archiving a project archives all child workspaces

系统 SHALL 在项目归档成功的同一事务内，将该项目下的全部工作区标记为已归档，并保留项目与工作区数据供查询。

#### Scenario: Archive an active project with workspaces
- **WHEN** 用户归档一个包含一个或多个工作区的进行中项目
- **THEN** 项目变为已归档，所有子工作区也变为已归档，且后续查询能看到这些状态

#### Scenario: Archive an active project without workspaces
- **WHEN** 用户归档一个没有工作区的进行中项目
- **THEN** 项目变为已归档，操作成功且不创建虚假的工作区记录

### Requirement: Restoring a project does not restore child workspaces

系统 SHALL 允许恢复已归档项目，但恢复操作 MUST 保持其工作区的已归档状态。

#### Scenario: Restore a project with archived workspaces
- **WHEN** 用户恢复一个包含已归档工作区的项目
- **THEN** 项目变为进行中，所有工作区仍为已归档

### Requirement: Archived projects and workspaces are protected from entry and writes

系统 SHALL 保留已归档项目及工作区的查询能力，并拒绝会新增、修改、删除或进入归档资源的操作。

#### Scenario: Query an archived project
- **WHEN** 用户查询已归档项目或其工作区列表
- **THEN** 系统返回资源摘要与归档状态，不因归档而隐藏可查询数据

#### Scenario: Enter an archived workspace
- **WHEN** 用户尝试进入已归档工作区，包括直接访问其会话地址
- **THEN** 系统拒绝进入并返回稳定业务错误，工作区内容不被修改

#### Scenario: Write to an archived project
- **WHEN** 用户对已归档项目发起项目修改、项目初始化或工作区新增、修改、删除请求
- **THEN** 系统拒绝请求并保持项目、工作区及关联资源不变

### Requirement: Workspace archive and restore require an active project

系统 SHALL 只允许在所属项目未归档时归档或恢复单个工作区；恢复后的工作区才允许进入。

#### Scenario: Archive a workspace under an active project
- **WHEN** 用户归档一个所属项目处于进行中的工作区
- **THEN** 工作区变为已归档并从可进入工作区集合中移除

#### Scenario: Restore a workspace under an active project
- **WHEN** 用户恢复一个所属项目处于进行中的已归档工作区
- **THEN** 工作区变为进行中并重新允许进入

#### Scenario: Restore a workspace under an archived project
- **WHEN** 用户尝试恢复一个所属项目仍处于已归档状态的工作区
- **THEN** 系统拒绝请求并要求先恢复项目

### Requirement: Users can manage archived projects from the settings menu

系统 SHALL 在项目页提供“设置”下拉菜单，并在其中提供“归档管理”入口，用于查看已归档项目及发起项目恢复。

#### Scenario: Open archive management
- **WHEN** 用户点击项目页的“设置”并选择“归档管理”
- **THEN** 系统展示已归档项目列表及其状态，并为每个项目提供“恢复项目”操作

#### Scenario: Restore a project from archive management
- **WHEN** 用户在归档管理中成功恢复项目
- **THEN** 项目从已归档列表移除并回到进行中列表，同时提示其工作区仍需单独恢复

#### Scenario: Archive management request fails
- **WHEN** 归档项目或恢复项目请求失败
- **THEN** 页面停止加载、保留当前列表与操作上下文，并展示可理解的错误和重试路径
