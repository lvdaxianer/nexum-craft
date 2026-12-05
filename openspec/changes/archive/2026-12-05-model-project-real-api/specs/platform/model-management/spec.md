# Spec Delta

## MODIFIED Requirements

### Requirement: Model catalog is filterable

系统 SHALL 展示模型目录，并支持按模型类型、启用状态和关键字筛选模型；同一种类型的多个模型必须同时可展示。

#### Scenario: Filter models by type

- **WHEN** 管理员选择“文本生成”或“多模态”类型
- **THEN** 页面只展示所选类型的全部模型，并保留每个模型的状态，不展示默认标记

#### Scenario: Empty filtered result

- **WHEN** 当前筛选条件没有匹配模型
- **THEN** 页面展示明确的空状态和可清除筛选的操作

## REMOVED Requirements

### Requirement: Each model type has at most one default

**Reason**: 项目必须显式选择模型，同类型模型需要支持多个并存，不再存在平台级默认模型。

**Migration**: 新版本 API 不再接受或返回 `isDefault`，移除设置默认路由；数据库迁移删除旧默认字段。已有模型保留名称、类型、启用状态、能力和凭据等其它配置，项目通过显式模型 ID 绑定。

### Requirement: Model lifecycle protects active defaults

**Reason**: 默认模型概念已移除，停用或删除不应再要求先替换默认模型。

**Migration**: 前端移除默认按钮、默认标签和默认复选框；后端移除默认保护分支，继续对已被项目引用的模型执行资源冲突保护。

## ADDED Requirements

### Requirement: Model lifecycle supports explicit status changes

系统 SHALL 支持模型启用、停用和删除，且模型的启停或删除不得因为默认状态而被阻止；已被项目引用的模型删除必须返回稳定冲突错误。

#### Scenario: Enable or disable a model

- **WHEN** 管理员对任意模型执行启用或停用操作
- **THEN** 系统只更新该模型的启用状态，并向管理员反馈操作结果

#### Scenario: Confirm deletion

- **WHEN** 管理员点击模型的删除操作
- **THEN** 系统先展示删除确认信息，只有明确确认后才删除模型；若模型已被项目引用，系统返回稳定冲突错误并保留模型
