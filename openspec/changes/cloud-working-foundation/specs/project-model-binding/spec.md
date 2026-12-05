# Spec Delta

## MODIFIED Requirements

### Requirement: Project requires one model of each supported type

系统 SHALL 要求项目创建和更新请求同时提供一个 `text-generation` 模型 ID 和一个 `multimodal` 模型 ID，并在项目或会话绑定创建时保存不可变的模型配置快照。

#### Scenario: Create project with both models

- **WHEN** 用户提交合法项目资料以及两类已启用模型 ID
- **THEN** 系统创建项目并持久化两个模型绑定及其配置快照，返回项目 ID、项目资料和模型摘要

#### Scenario: Reject project without both models

- **WHEN** 用户缺少任一模型 ID 或提交空值
- **THEN** 系统返回参数校验错误，不创建或修改项目

#### Scenario: Preserve the model snapshot after model changes

- **WHEN** 项目创建后平台管理员修改了模型显示名称或默认配置
- **THEN** 已创建项目和已绑定会话仍保留创建时的模型配置快照，除非用户明确发起项目模型更新

### Requirement: Project model bindings are validated in the server

系统 SHALL 校验绑定模型存在、属于当前平台、处于启用状态且类型与绑定字段匹配，并在初始化 Saga 中再次校验。

#### Scenario: Reject a disabled model

- **WHEN** 用户使用已停用模型创建或更新项目
- **THEN** 系统返回稳定业务错误，项目数据保持不变

#### Scenario: Reject a mismatched model type

- **WHEN** 用户把多模态模型填入文本模型字段，或反向填入
- **THEN** 系统返回参数或业务校验错误，不写入项目

#### Scenario: Reject a model outside the platform

- **WHEN** 用户提交不属于当前平台的模型 ID
- **THEN** 系统返回安全的未找到或无权限错误，不泄露其它平台资源信息

### Requirement: Project responses expose persisted model selections

系统 SHALL 在项目列表和项目详情响应中返回两个已持久化的模型 ID 及其可展示摘要，并在初始化成功响应中返回会话所使用的配置快照摘要。

#### Scenario: Reload project after creation

- **WHEN** 用户创建项目后重新加载项目列表或项目详情
- **THEN** 响应仍包含创建时选择的两个模型，不使用默认模型替代

### Requirement: Project resource operations are platform-scoped

系统 SHALL 对项目的读取、更新和删除校验当前用户的平台范围，并在写入操作中使用单事务保持项目与模型绑定一致。

#### Scenario: Cross-platform project access is rejected

- **WHEN** 用户请求其它平台的项目
- **THEN** 系统拒绝请求且不返回项目内容

#### Scenario: Failed project write rolls back

- **WHEN** 项目写入在模型校验或持久化阶段失败
- **THEN** 系统不留下缺少模型绑定的半成品项目
