# Model Management API and Persistence

## ADDED Requirements

### Requirement: Model catalog is backed by a platform-scoped API

系统 SHALL 通过经过认证的模型管理 API 持久化平台级模型目录。列表接口 SHALL 支持关键字、模型类型、启用状态和有界分页；所有查询 SHALL 自动限定当前平台。

#### Scenario: Query persisted models

- **WHEN** 已认证管理员请求模型列表并传入筛选条件
- **THEN** 服务从当前平台数据库读取匹配模型，并返回稳定的分页响应

#### Scenario: Reject an unbounded page request

- **WHEN** 客户端请求超过服务端允许上限的 pageSize
- **THEN** 服务返回统一参数错误，且不执行模型写入或无界查询

### Requirement: Model mutations enforce server-side business rules

系统 SHALL 在服务端校验模型名称、服务来源、模型标识、类型、上下文长度和能力标签；模型标识在平台范围内唯一，未知字段不得修改受保护状态。

#### Scenario: Create a valid persisted model

- **WHEN** 具有模型管理权限的管理员提交合法模型配置
- **THEN** 服务在事务中持久化模型并返回不包含凭据的模型摘要

#### Scenario: Reject duplicate model identifier

- **WHEN** 管理员提交当前平台已存在的模型标识
- **THEN** 服务返回稳定冲突错误，且数据库中已有模型不发生变化

### Requirement: Default model changes are atomic and type-scoped

系统 SHALL 在事务中切换同类型默认模型，并由数据库唯一约束与并发控制共同保证每个平台、每种模型类型最多一个默认模型。不同模型类型的默认模型 SHALL 相互独立。

#### Scenario: Concurrent default changes

- **WHEN** 两个请求同时为同一类型设置不同的启用模型为默认
- **THEN** 最终数据库状态只保留一个默认模型，失败请求返回稳定冲突错误且不产生半更新状态

### Requirement: Protected mutations are authenticated, authorized and auditable

系统 SHALL 要求模型查询和变更接口使用有效登录会话；模型变更 SHALL 要求平台模型管理权限，并为创建、编辑、启停、设默认和删除记录成功或失败的审计摘要。

#### Scenario: Unauthenticated mutation

- **WHEN** 未认证请求调用模型变更接口
- **THEN** 服务返回统一未认证错误且不改变模型数据

#### Scenario: Unauthorized mutation

- **WHEN** 已认证但没有模型管理权限的用户调用模型变更接口
- **THEN** 服务返回统一无权限错误且不改变模型数据

### Requirement: Model credentials remain outside the model contract

系统 SHALL 不接收、不持久化、不返回公司统一 Key 原文；API 响应只能返回 provider 和模型配置摘要。

#### Scenario: Inspect persisted model

- **WHEN** 管理员查询或编辑模型
- **THEN** 响应和审计详情不包含 Key、密码、访问令牌或其他凭据原文
