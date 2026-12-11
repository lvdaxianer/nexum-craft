# platform/project-archive-lifecycle Specification

## Purpose
定义平台项目归档、逻辑删除、数据保留和前端生命周期边界，确保已删除项目退出常规访问，同时保留工作区、统计与审计历史记录。

## Requirements

### Requirement: Only archived projects can be logically deleted

系统 SHALL 只允许已归档且未逻辑删除的项目执行删除；删除必须写入逻辑删除标记，不得物理删除项目或其关联工作区、统计和审计数据。

#### Scenario: Reject deleting an active project
- **WHEN** 用户对未归档项目调用删除接口
- **THEN** 系统返回 `409 PROJECT_ARCHIVE_REQUIRED`，项目及其关联数据保持不变

#### Scenario: Logically delete an archived project
- **WHEN** 用户对已归档项目调用删除接口
- **THEN** 系统返回 `204`，项目保留在数据库中并记录 `deleted=true`、删除时间和操作者，关联工作区仍可在持久化层查到

### Requirement: Deleted projects are outside the normal project boundary

系统 SHALL 从项目列表、详情、恢复、进入和会话重试查询中排除已逻辑删除项目，并将外部访问按 `404 NOT_FOUND` 处理。

#### Scenario: Deleted project cannot be restored or entered
- **WHEN** 用户在项目逻辑删除后查询详情、恢复项目或重试其会话初始化
- **THEN** 系统返回 `404 NOT_FOUND`，且不创建或修改会话

### Requirement: Deleted project names can be reused

系统 SHALL 只在 `deleted=false` 范围内校验同平台项目名称唯一性。

#### Scenario: Recreate a deleted project with the same name
- **WHEN** 用户逻辑删除项目后创建同平台同名项目
- **THEN** 新项目创建成功且拥有不同 ID，已删除项目的历史记录仍被保留

### Requirement: Archived project deletion is explicitly confirmed

前端 SHALL 只在已归档项目的项目设置中展示删除入口，发送删除请求前必须经过明确的二次确认；请求期间按钮保持忙碌并阻止重复提交，失败时保留项目和操作上下文。

#### Scenario: Confirm deletion from archive management
- **WHEN** 用户在已归档项目设置中确认删除且接口成功
- **THEN** 前端从当前列表和详情缓存移除项目并关闭抽屉

#### Scenario: Preserve context after deletion failure
- **WHEN** 删除请求失败
- **THEN** 前端停止忙碌状态、保留项目和抽屉上下文，并展示可理解的错误

### Requirement: Deleted project names can be reused without active duplicates

系统 SHALL 只在 `deleted=false` 范围内校验同平台项目名称唯一性，且名称比较必须大小写不敏感；逻辑删除的项目及其关联历史数据必须保留。

#### Scenario: Recreate a deleted project with the same name

- **WHEN** 用户逻辑删除项目后创建同平台同名项目
- **THEN** 新项目创建成功且拥有不同 ID，已删除项目的历史记录仍被保留

#### Scenario: Active project names remain case-insensitively unique

- **WHEN** 用户创建与同平台未逻辑删除项目仅大小写不同的项目
- **THEN** 系统返回稳定的 `409 CONFLICT`，且不创建重复活动项目
