# platform/model-management Specification

## Purpose
为平台管理员提供可维护的模型目录，让文本生成与多模态模型能够独立管理、启停和选择默认模型，并为后续项目与工作区引用提供稳定的模型信息。

## Requirements

### Requirement: Model catalog is filterable

系统 SHALL 展示模型目录，并支持按模型类型、启用状态和关键字筛选模型。

#### Scenario: Filter models by type

- **WHEN** 管理员选择“文本生成”或“多模态”类型
- **THEN** 页面只展示所选类型的模型，并保留每个模型的状态和默认标记

#### Scenario: Empty filtered result

- **WHEN** 当前筛选条件没有匹配模型
- **THEN** 页面展示明确的空状态和可清除筛选的操作

### Requirement: Model form supports create and edit

系统 SHALL 通过右侧抽屉中的表单完成模型新增和编辑，表单必须校验名称、模型标识、类型和上下文长度等必填信息。

#### Scenario: Create a valid model

- **WHEN** 管理员填写合法模型信息并提交新增表单
- **THEN** 系统创建模型并关闭抽屉，在列表中展示新模型及其类型和启用状态

#### Scenario: Reject invalid model form

- **WHEN** 管理员提交缺少必填项或格式不合法的表单
- **THEN** 系统保留抽屉和用户输入，标注字段错误且不创建或修改模型

#### Scenario: Edit an existing model

- **WHEN** 管理员打开某个模型的编辑操作
- **THEN** 右侧抽屉以该模型当前值填充表单，提交后只更新对应模型

### Requirement: Each model type has at most one default

系统 SHALL 在每个模型类型范围内维护唯一默认模型，设置新默认模型时必须取消同类型原默认模型。

#### Scenario: Set a new default model

- **WHEN** 管理员将同类型的启用模型设置为默认
- **THEN** 新模型成为该类型唯一默认模型，原默认模型变为非默认

#### Scenario: Default models are independent by type

- **WHEN** 管理员设置文本生成模型或多模态模型的默认状态
- **THEN** 只改变对应类型的默认模型，不改变另一类型的默认模型

### Requirement: Model lifecycle protects active defaults

系统 SHALL 支持模型启用、停用和删除，并禁止直接停用或删除当前默认模型。

#### Scenario: Enable or disable a non-default model

- **WHEN** 管理员对非默认模型执行启用或停用操作
- **THEN** 系统只更新该模型的启用状态，并向管理员反馈操作结果

#### Scenario: Protect the default model

- **WHEN** 管理员尝试停用或删除当前默认模型
- **THEN** 系统拒绝该操作，并提示先为同类型模型设置新的默认模型

#### Scenario: Confirm deletion

- **WHEN** 管理员点击非默认模型的删除操作
- **THEN** 系统先展示删除确认信息，只有明确确认后才删除模型

### Requirement: Platform credentials remain hidden

系统 SHALL 只展示模型的服务来源和配置摘要，不得在模型列表或模型表单中展示公司统一 Key 原文。

#### Scenario: View model details

- **WHEN** 管理员查看或编辑模型
- **THEN** 页面展示服务来源、模型标识和能力信息，但不展示任何 Key 原文
