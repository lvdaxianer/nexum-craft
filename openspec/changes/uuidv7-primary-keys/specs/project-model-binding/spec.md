# Spec Delta

## ADDED Requirements

### Requirement: Project and model binding identifiers are UUID strings

系统 SHALL 使用 UUID 字符串标识项目和模型配置，并在项目创建、更新、查询和删除时按 UUID 校验两个模型绑定属于当前平台且类型匹配。

#### Scenario: Project creation persists UUID model bindings

- **WHEN** 用户提交合法项目资料以及两个已启用模型的 UUID
- **THEN** 系统创建项目并返回项目 UUID、文本模型 UUID 和多模态模型 UUID

#### Scenario: Numeric model binding is rejected

- **WHEN** 用户使用旧的数值模型 ID 创建或更新项目
- **THEN** 系统返回参数校验错误，不创建或修改项目

#### Scenario: Reload preserves UUID bindings

- **WHEN** 用户重新加载已创建项目
- **THEN** 返回的项目和模型绑定 UUID 与持久化记录一致，不转换为数值或平台默认模型
