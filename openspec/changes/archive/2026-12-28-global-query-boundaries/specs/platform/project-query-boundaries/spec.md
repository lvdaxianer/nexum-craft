# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Project options are an independent lightweight resource

系统 SHALL 提供仅包含项目 ID、名称和可筛选状态的轻量 options 读取能力；项目卡片列表不得为 options 调用方额外加载详情字段。

#### Scenario: Load project options for a selector
- **WHEN** Token 使用或其它筛选器显式请求项目 options
- **THEN** 响应只返回当前平台可见项目的 ID、名称、归档/活动状态和稳定排序，不返回工作区、成员、模型或仓库详情

#### Scenario: Closed selector does not load options
- **WHEN** 用户进入页面但未打开需要项目筛选的控件
- **THEN** 页面不得提前请求项目 options，打开控件或显式触发筛选时才加载该资源
