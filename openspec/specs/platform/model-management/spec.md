# platform/model-management Specification

## Purpose
为平台管理员提供可维护的模型目录，让文本生成与多模态模型能够独立管理、启停和选择默认模型，并为后续项目与工作区引用提供稳定的模型信息。

## Requirements

### Requirement: Model catalog is filterable

系统 SHALL 展示模型目录，并支持按模型类型、启用状态和关键字筛选模型；同一种类型的多个模型必须同时可展示。

#### Scenario: Filter models by type

- **WHEN** 管理员选择“文本生成”或“多模态”类型
- **THEN** 页面只展示所选类型的全部模型，并保留每个模型的状态，不展示默认标记

#### Scenario: Empty filtered result

- **WHEN** 当前筛选条件没有匹配模型
- **THEN** 页面展示明确的空状态和可清除筛选的操作

### Requirement: Model form supports create and edit

系统 SHALL 通过右侧抽屉中的表单完成模型新增和编辑，表单必须校验名称、模型标识、类型、上下文长度和最大输出 token 数等必填信息；最大输出 token 数 SHALL 为正整数且不得超过上下文长度。

#### Scenario: Create a valid model

- **WHEN** 管理员填写包含上下文长度和最大输出 token 数的合法模型信息并提交新增表单
- **THEN** 系统保存两个容量字段并关闭抽屉，在列表中展示新模型及其类型和启用状态，并在后续 Runtime 同步时使用已保存值

#### Scenario: Reject invalid model capacity

- **WHEN** 管理员未填写最大输出 token 数，或填写的值大于上下文长度
- **THEN** 系统保留抽屉和用户输入，标注容量字段错误且不创建或修改模型

#### Scenario: Reject invalid model form

- **WHEN** 管理员提交缺少名称、模型标识、类型或其他必填项的表单
- **THEN** 系统保留抽屉和用户输入，标注字段错误且不创建或修改模型

#### Scenario: Edit an existing model

- **WHEN** 管理员打开某个模型的编辑操作
- **THEN** 右侧抽屉以该模型当前上下文长度和最大输出 token 数填充表单，提交后只更新对应模型

### Requirement: Platform credentials remain hidden

系统 SHALL 只展示模型的服务来源和配置摘要，不得在模型列表或模型表单中展示公司统一 Key 原文。

#### Scenario: View model details

- **WHEN** 管理员查看或编辑模型
- **THEN** 页面展示服务来源、模型标识和能力信息，但不展示任何 Key 原文

### Requirement: Model lifecycle supports explicit status changes

系统 SHALL 支持模型启用、停用和删除，且模型的启停或删除不得因为默认状态而被阻止；已被项目引用的模型删除必须返回稳定冲突错误。

#### Scenario: Enable or disable a model

- **WHEN** 管理员对任意模型执行启用或停用操作
- **THEN** 系统只更新该模型的启用状态，并向管理员反馈操作结果

#### Scenario: Confirm deletion

- **WHEN** 管理员点击模型的删除操作
- **THEN** 系统先展示删除确认信息，只有明确确认后才删除模型；若模型已被项目引用，系统返回稳定冲突错误并保留模型
