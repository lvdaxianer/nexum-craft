# platform/workspace-query-boundaries Specification

## Purpose
为工作区页面提供轻量、分页且可恢复的卡片读取边界，使项目和任务关联数据按当前页批量组装，完整路径与任务详情只在用户打开详情层后读取。

## Requirements

### Requirement: Workspace cards exclude detail-only fields

工作区列表 SHALL 只返回卡片展示所需字段和分页元数据；路径、agent task 正文、快照和其它详情字段 SHALL 由独立详情读取提供。

#### Scenario: Load workspace cards
- **WHEN** 用户打开工作区列表
- **THEN** 响应返回工作区 ID、名称、项目摘要、类型、分支、状态、标签、更新时间和分页元数据，不返回详情正文或文件内容

#### Scenario: Empty workspace page
- **WHEN** 合法筛选条件没有工作区
- **THEN** 返回成功的空分页结果，且不执行项目、任务或其它关联资源读取

### Requirement: Workspace card associations are batch assembled

工作区列表 SHALL 按当前页工作区 ID 和项目 ID 批量读取项目、任务及其它卡片关联数据，并在内存中按 ID 组装；响应映射循环不得执行 repository 或远程调用。

#### Scenario: Query count is bounded by page shape
- **WHEN** 当前页工作区数量从 1 增长到多个
- **THEN** 主体查询、项目批量查询和任务批量查询次数保持固定批次，不随工作区数量线性增长

#### Scenario: Associations respect platform scope
- **WHEN** 存在其它平台具有相同项目名或工作区 ID 的关联数据
- **THEN** 卡片只返回当前平台和当前用户可见范围内的关联摘要

### Requirement: Workspace details load lazily

系统 SHALL 在用户打开工作区详情抽屉后，按工作区 ID 独立读取路径、任务详情、快照或文件相关数据；列表页不得提前发起这些请求。

#### Scenario: Open workspace detail
- **WHEN** 用户打开指定工作区详情抽屉
- **THEN** 系统请求该工作区详情并展示局部 loading、错误或可重试状态

#### Scenario: Closed detail stays unloaded
- **WHEN** 用户仅浏览工作区卡片列表
- **THEN** 系统不得请求工作区详情、快照、路径内容或文件正文
