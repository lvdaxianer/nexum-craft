# platform/project-query-boundaries Specification

## Purpose

为项目列表、项目统计和项目详情提供清晰且可演进的读取边界，避免列表为了展示卡片而加载详情资源，并确保同一列表页不会因项目数量增长产生逐项目查询。

## Requirements

### Requirement: Project card list returns only card data

项目列表接口 SHALL 返回卡片所需的项目字段和分页元数据，不得要求调用方通过列表响应获得模型、模板、仓库详情或完整编辑字段；工作区数量 SHALL 由服务端返回，成员数量 SHALL 保持现有稳定语义。

#### Scenario: Load project cards
- **WHEN** 用户请求带有关键字、归档状态和分页参数的项目列表
- **THEN** 响应返回项目卡片字段、工作区数量、成员数量以及 `page`、`pageSize`、`total` 和 `totalPages`，不返回模型详情、模板详情、仓库配置明细或完整编辑正文

#### Scenario: Empty project page
- **WHEN** 合法筛选条件没有项目
- **THEN** 接口返回成功的空 `items` 和完整分页元数据，不触发任何按项目 ID 的详情读取或关联批量查询

### Requirement: Project list assembles related card data in batches

项目列表 SHALL 先读取当前页项目，再按当前页项目 ID 批量读取卡片所需的关联聚合数据，并在内存中按项目 ID 组装；不得在项目循环中执行数据库或远程读取。

#### Scenario: Query count is independent of project count
- **WHEN** 当前页分别包含 1 个和多个项目
- **THEN** 项目基础查询、工作区聚合查询和必要的总数查询次数不随项目数量线性增加，响应中的关联数据与项目 ID 正确匹配

#### Scenario: Association is scoped to the current platform
- **WHEN** 当前页包含当前平台项目且数据库中存在其它平台的同名关联资源
- **THEN** 返回的工作区数量只统计当前平台且属于对应项目的资源，不泄露其它平台数据

### Requirement: Project summary is an independent aggregate resource

系统 SHALL 提供独立的项目汇总接口，按当前用户的平台和项目可见范围分别返回进行中和已归档项目数量；已删除项目不得计入任一数量。

#### Scenario: Load project tab counts

- **WHEN** 用户进入项目页或刷新项目汇总
- **THEN** 汇总接口返回 `activeCount` 和 `archivedCount`，且两者使用与项目列表相同的权限和平台范围

#### Scenario: Summary failure does not invalidate cards

- **WHEN** 项目列表请求成功但汇总接口失败
- **THEN** 页面仍显示项目卡片，汇总区域显示可重试的局部错误，不把卡片列表误判为加载失败

### Requirement: Project detail remains lazy and complete

项目详情接口 SHALL 保留模型摘要、模板摘要和仓库配置等详情字段；这些字段只能在用户打开项目详情层或显式请求详情时读取，列表请求不得提前加载。

#### Scenario: Open project detail

- **WHEN** 用户打开指定项目详情层
- **THEN** 系统按项目 ID返回该项目的完整详情，并单独加载该项目工作区列表

#### Scenario: Closed detail does not read detail resources

- **WHEN** 用户只进入项目列表且没有打开详情层
- **THEN** 系统不请求项目详情、模型详情、模板详情、仓库配置或按项目 ID的工作区列表

### Requirement: Project options are an independent lightweight resource

系统 SHALL 提供仅包含项目 ID、名称和可筛选状态的轻量 options 读取能力；项目卡片列表不得为 options 调用方额外加载详情字段。

#### Scenario: Load project options for a selector
- **WHEN** Token 使用或其它筛选器显式请求项目 options
- **THEN** 响应只返回当前平台可见项目的 ID、名称、归档/活动状态和稳定排序，不返回工作区、成员、模型或仓库详情

#### Scenario: Closed selector does not load options
- **WHEN** 用户进入页面但未打开需要项目筛选的控件
- **THEN** 页面不得提前请求项目 options，打开控件或显式触发筛选时才加载该资源
