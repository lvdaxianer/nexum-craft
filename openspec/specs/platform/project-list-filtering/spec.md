# platform/project-list-filtering Specification

## Purpose
为项目列表提供可分享、可恢复的名称关键字筛选能力，让用户能够在项目数量增长时快速定位目标项目，并保持现有归档状态筛选的一致体验。

## Requirements

### Requirement: Project list supports name keyword filtering

系统 SHALL 在项目卡片列表中按用户输入的关键字对项目名称执行不区分大小写的包含匹配，并将匹配结果与当前进行中或已归档状态筛选叠加；列表必须以显式页码和页大小返回有限结果，并只返回卡片展示所需字段。

#### Scenario: Filter projects by name

- **WHEN** 用户输入关键字 `Nexum`
- **THEN** 列表只显示项目名称中包含 `Nexum` 的项目，项目描述和来源内容不参与匹配

#### Scenario: Combine keyword and archive filters

- **WHEN** 用户输入关键字并切换进行中或已归档标签
- **THEN** 列表只显示同时满足名称关键字和所选归档状态的项目

#### Scenario: Return a bounded project page

- **WHEN** 用户未指定页码和页大小请求项目列表
- **THEN** 系统返回第 1 页且最多 10 个项目，并返回 `page`、`pageSize`、`total` 和 `totalPages` 元数据

### Requirement: Keyword filter is represented in the URL

系统 SHALL 使用 `/projects?like=<keyword>` 表示非空关键字，并在打开或刷新该 URL 时恢复相同筛选结果；清空关键字时 SHALL 移除 `like` 参数并保留其它 URL 查询状态，分页页码变化 SHALL 使用 `page` 查询参数表示。

#### Scenario: Restore filter from a shared URL

- **WHEN** 用户打开 `/projects?like=payment`
- **THEN** 输入框显示 `payment`，列表显示名称包含 `payment` 的项目

#### Scenario: Clear the keyword filter

- **WHEN** 用户清空关键字
- **THEN** `like` 参数从 URL 中移除，列表恢复当前归档标签下的第 1 页结果

#### Scenario: Reset page after filter changes

- **WHEN** 用户在第 3 页切换归档标签或修改名称关键字
- **THEN** 页面把页码重置为第 1 页，并忽略此前请求的过期响应

### Requirement: Filtered empty results are explained

系统 SHALL 在关键字筛选没有匹配项目时显示明确的无匹配提示，并提供清除关键字后恢复列表的操作入口；空页和请求失败必须保留筛选上下文并提供可恢复操作。

#### Scenario: No project matches the keyword

- **WHEN** 用户输入没有匹配项目名称的关键字
- **THEN** 页面显示无匹配提示和清除筛选入口，不显示误导性的“暂无项目”创建引导

#### Scenario: Page request fails

- **WHEN** 当前页请求失败
- **THEN** 页面保留已有卡片、显示可理解的错误和重试入口，不清除当前筛选条件
