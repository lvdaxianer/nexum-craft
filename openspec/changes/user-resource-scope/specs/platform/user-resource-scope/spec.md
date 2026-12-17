# platform/user-resource-scope Specification

## Purpose

为私有化平台建立个人资源数据范围，使普通用户只能看到和操作自己的项目、工作区、会话及工作台数据，同时保留平台管理员对当前平台全部资源的管理能力。

## ADDED Requirements

### Requirement: Projects have an authenticated owner scope

系统 SHALL 为每个项目保存所属用户，并在普通用户查询项目列表、详情或执行项目操作时只允许访问当前认证用户拥有的项目。新建项目 SHALL 使用当前认证用户的 ID，不接受调用方传入的所有者 ID。

#### Scenario: User lists only owned projects

- **WHEN** 普通用户查询项目列表
- **THEN** 系统只返回该用户拥有且未逻辑删除的项目，不返回其他用户项目

#### Scenario: User cannot access a foreign project by ID

- **WHEN** 普通用户使用其他用户的项目 ID 查询、修改、归档或删除项目
- **THEN** 系统返回 `NOT_FOUND`，不返回项目内容且不改变目标项目

#### Scenario: New project uses the authenticated user

- **WHEN** 用户创建合法项目
- **THEN** 系统将当前认证用户保存为项目所有者，忽略任何客户端所有者字段

### Requirement: Workspaces inherit project ownership

系统 SHALL 通过项目所有者判定工作区的用户范围。普通用户只能查询和操作自己项目下的工作区及其任务、快照、版本、文件、终端和同步资源。

#### Scenario: User lists only owned project workspaces

- **WHEN** 普通用户查询全部工作区或指定项目的工作区
- **THEN** 系统只返回其拥有项目下的工作区

#### Scenario: User cannot operate a foreign workspace

- **WHEN** 普通用户使用其他用户项目下的工作区 ID调用详情、重命名、删除、终端、快照、版本或同步接口
- **THEN** 系统返回 `NOT_FOUND` 或既有安全资源错误，不执行操作

#### Scenario: Administrator creates a workspace in a visible project

- **WHEN** 平台管理员为任一可见项目创建或克隆工作区
- **THEN** 系统允许操作，且工作区继续继承该项目的所有者范围

### Requirement: Sessions use owner scope

系统 SHALL 对普通用户的会话列表、详情、标签、Fork、归档、恢复和 Runtime 桥接请求使用当前认证用户范围。平台管理员 SHALL 能查询和管理当前平台内全部会话。

#### Scenario: User lists only owned sessions

- **WHEN** 普通用户查询会话列表或标签
- **THEN** 系统只返回当前用户拥有的会话和标签

#### Scenario: User cannot bridge a foreign session

- **WHEN** 普通用户使用其他用户的会话 ID访问详情、消息、事件或权限桥接接口
- **THEN** 系统拒绝请求并不转发到 Runtime

#### Scenario: Administrator lists all platform sessions

- **WHEN** 平台管理员查询会话列表
- **THEN** 系统返回当前平台内全部用户的会话，并保持分页与筛选规则

### Requirement: Platform administrators can view all personal resources

系统 SHALL 仅对 `platform-admin` 角色开放平台内全部项目、工作区、会话和工作台数据范围；普通用户即使拥有其他功能权限也不得通过查询参数或资源 ID扩大范围。

#### Scenario: Administrator sees all users' projects and workspaces

- **WHEN** 平台管理员查询项目或工作区
- **THEN** 系统返回当前平台内所有用户拥有的资源

#### Scenario: Non-administrator cannot widen scope

- **WHEN** 普通用户提交其他用户 ID、平台范围参数或其他筛选参数
- **THEN** 系统忽略或拒绝该范围参数，结果仍限制在当前用户资源内

### Requirement: Dashboard follows the same resource scope

系统 SHALL 使用当前认证用户的资源范围聚合工作台统计、项目摘要和活动记录。平台管理员 SHALL 查看当前平台全部聚合数据。

#### Scenario: User dashboard contains only personal data

- **WHEN** 普通用户打开或刷新工作台
- **THEN** 项目数、工作区数、运行任务数、最近项目和活动记录均只来自当前用户资源

#### Scenario: Administrator dashboard contains platform data

- **WHEN** 平台管理员打开或刷新工作台
- **THEN** 工作台聚合当前平台全部用户的项目、工作区、任务和活动

### Requirement: Existing projects receive a safe owner during upgrade

系统 SHALL 在升级已有数据库时将没有所有者的历史项目幂等归属到当前平台内置平台管理员；应用启动完成资源回填前不得接受业务请求。

#### Scenario: Existing project is assigned to built-in administrator

- **WHEN** 应用升级后发现历史项目缺少所有者
- **THEN** 系统将其归属到当前平台的内置平台管理员且不删除项目或工作区

#### Scenario: Ownership backfill is idempotent

- **WHEN** 应用重复启动或重复执行资源回填
- **THEN** 系统不改写已有项目所有者且不产生重复数据
