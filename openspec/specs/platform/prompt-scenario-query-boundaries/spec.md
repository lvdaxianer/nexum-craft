# platform/prompt-scenario-query-boundaries Specification

## Purpose
为提示词和场景模板提供卡片、编辑选项、详情与版本历史的分层读取能力，避免列表阶段逐条读取当前版本、技能来源和完整正文。

## Requirements

### Requirement: Prompt cards exclude full content

提示词列表 SHALL 返回名称、描述、状态、当前版本摘要和受限长度的预览字段；完整 prompt content SHALL 由独立详情或编辑读取提供。

#### Scenario: Load prompt cards
- **WHEN** 用户打开提示词资源列表
- **THEN** 响应返回卡片字段和分页元数据，不为每个提示词单独查询当前版本，也不返回完整正文

#### Scenario: Open prompt editor
- **WHEN** 用户打开指定提示词编辑抽屉
- **THEN** 系统按提示词 ID 独立读取完整正文和编辑所需版本信息，并提供局部加载失败重试

### Requirement: Scenario template cards use batched associations

场景模板列表 SHALL 返回卡片字段、技能数量和可用性摘要；模板技能关系、prompt、版本和存储可用性 SHALL 按当前页模板 ID 批量准备后在内存组装。

#### Scenario: Load scenario cards
- **WHEN** 管理员请求场景模板分页列表
- **THEN** 响应返回卡片字段和分页元数据，查询次数不随模板数量线性增长，列表映射循环不执行数据库或远程存储读取

#### Scenario: Empty scenario page
- **WHEN** 筛选条件没有场景模板
- **THEN** 返回空分页且不执行技能、prompt、版本或对象存储关联读取

### Requirement: Scenario template options and details are lazy

系统 SHALL 将项目创建所需模板 options、管理员编辑详情和版本历史作为独立读取资源；未打开编辑器或版本抽屉时不得读取完整技能文件、prompt 正文或版本快照。

#### Scenario: Load template options
- **WHEN** 项目创建表单或模板选择器显式请求 options
- **THEN** 只返回当前平台可用模板及当前版本摘要，不返回完整技能文件和正文

#### Scenario: Open template detail or history
- **WHEN** 管理员打开模板编辑抽屉或某个版本历史
- **THEN** 系统按模板/版本 ID 读取所需完整快照，失败时只影响当前抽屉且可重试
