# Spec Delta

## Purpose

为每个项目提供可持续沉淀、编辑和检索的资料空间，使项目资料与工作区解耦，并让用户和项目内 AI 都能在权限范围内使用同一套资料。

## ADDED Requirements

### Requirement: Project materials are isolated and paginated

系统 SHALL 将每份资料归属于一个项目，资料列表 SHALL 使用显式分页，并且资料查询、修改、下载和搜索 SHALL 只返回当前用户有权访问的项目资料。

#### Scenario: List project materials
- **WHEN** 用户打开有权访问的项目资料库
- **THEN** 系统返回该项目的分页资料列表、总数和每份资料的稳定 ID、标题、状态、分组、标签及更新时间

#### Scenario: Reject cross-project access
- **WHEN** 用户使用另一个项目的资料 ID 请求查看、修改、下载或搜索结果详情
- **THEN** 系统返回稳定的未找到或无权访问错误，且不泄露资料标题、正文或存储路径

### Requirement: Users can create and edit Markdown materials with preview

系统 SHALL 支持创建 Markdown 资料、修改标题和正文，并在编辑页面同时提供编辑区和实时预览区；保存结果 SHALL 以服务端版本为准。

#### Scenario: Create and edit material
- **WHEN** 用户创建资料并输入标题和 Markdown 正文
- **THEN** 系统保存资料并在预览区即时渲染标题、列表、引用、代码块和链接

#### Scenario: Autosave failure preserves input
- **WHEN** 自动保存因网络或服务端错误失败
- **THEN** 页面显示保存失败状态，保留当前编辑内容并提供再次保存入口

### Requirement: Material names are unique within a project group

系统 SHALL 允许资料分组和多标签；同一项目同一分组内的资料标题 SHALL 唯一，重命名或创建冲突时 SHALL 返回可理解的冲突错误并保留用户输入。

#### Scenario: Rename material
- **WHEN** 用户在资料列表或编辑页提交新的合法标题
- **THEN** 系统更新标题并保留资料 ID、正文、标签、分组和历史版本

#### Scenario: Duplicate title conflict
- **WHEN** 用户将资料创建或重命名为同一项目同一分组中已有的标题
- **THEN** 系统拒绝保存并提示同名资料已存在，不覆盖已有资料

### Requirement: Materials support active and deprecated lifecycle

系统 SHALL 只提供“正常”和“已废弃”两种资料状态；新资料默认为正常，废弃资料保留正文和历史版本，默认列表和 AI 搜索不得返回已废弃资料。

#### Scenario: Deprecate and restore material
- **WHEN** 有权限的用户废弃资料或恢复已废弃资料
- **THEN** 系统更新资料状态并返回最新资料，恢复后的资料重新出现在默认列表和搜索结果中

#### Scenario: Deprecated material is excluded by default
- **WHEN** 用户未选择查看已废弃资料
- **THEN** 默认列表和搜索结果不包含已废弃资料

### Requirement: Materials can be searched by text and metadata

系统 SHALL 支持按标题、正文、分组和标签搜索正常资料，并返回资料基本信息、命中摘要和可读取的稳定资料 ID；搜索请求和结果 SHALL 有明确的分页边界。

#### Scenario: Search material text
- **WHEN** 用户输入关键词搜索项目资料
- **THEN** 系统返回相关资料并优先展示标题或正文命中项，结果包含命中摘要

#### Scenario: Search empty result
- **WHEN** 项目内没有资料匹配关键词
- **THEN** 系统返回空结果和总数 0，不将其它项目的资料混入结果

### Requirement: Material edits are recoverable and concurrency-safe

系统 SHALL 为保存、上传、重命名、废弃和恢复提供忙碌状态、重复请求保护、失败重试和版本冲突反馈；过期版本不得覆盖更新版本。

#### Scenario: Stale edit conflict
- **WHEN** 用户提交基于旧版本的编辑，而资料已被其他保存操作更新
- **THEN** 系统返回版本冲突，保留服务端最新版本和用户当前输入，并允许用户重新载入或另存为

#### Scenario: Retry save safely
- **WHEN** 用户在保存失败后重复提交相同版本的内容
- **THEN** 系统最多产生一个对应版本，重复请求不会生成重复资料或覆盖更新版本

### Requirement: AI can search and read project materials within permission boundary

系统 SHALL 提供项目范围的资料搜索和读取入口，AI 只能读取当前项目、当前用户有权访问且状态为正常的资料，并且读取结果 SHALL 标注资料 ID、标题和命中来源。

#### Scenario: AI searches project materials
- **WHEN** 项目工作区会话调用资料搜索入口
- **THEN** 系统根据查询和可选标签、分组过滤返回相关资料片段及来源信息

#### Scenario: AI reads one material
- **WHEN** AI 使用搜索结果中的资料 ID 请求正文
- **THEN** 系统返回该资料的正文和版本信息；资料不存在、已废弃或不属于当前项目时拒绝读取
