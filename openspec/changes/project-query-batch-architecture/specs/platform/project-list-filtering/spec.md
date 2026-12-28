# Spec Delta

## MODIFIED Requirements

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
