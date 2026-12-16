# Spec Delta

## MODIFIED Requirements

### Requirement: Protected APIs enforce bounded input and content types

系统 SHALL 对 JSON 请求体、查询参数、分页参数和枚举值执行服务端校验，并对列表接口设置最大页大小；不符合契约的请求不得进入业务写入逻辑。新增审计和组织接口 SHALL 使用 path 表达资源标识、使用 query 表达分页与筛选、使用 body 承载写操作资源字段，并返回与实现一致的字段级校验详情。

#### Scenario: Unsupported content type is rejected
- **WHEN** 写入接口提交非支持的媒体类型
- **THEN** 系统返回稳定的参数错误且不改变数据

#### Scenario: Oversized page request is bounded
- **WHEN** 客户端请求超过上限的列表页大小
- **THEN** 系统拒绝该参数或按明确契约返回校验错误，不执行无界查询

#### Scenario: Resource IDs use path parameters
- **WHEN** 客户端读取、修改或逻辑删除指定审计、用户、部门或角色资源
- **THEN** 资源 ID 出现在 URL path 中，分页和筛选只出现在 query，资源字段只出现在 JSON body

## ADDED Requirements

### Requirement: 新增审计与组织接口必须保持统一成功和错误响应

系统 MUST 让新增的审计查询、用户管理、部门管理和角色管理接口遵循现有 `code/message/data` 成功信封及 `errorCode/message/traceId/details` 错误结构，HTTP 状态码必须区分校验、认证、授权、资源不存在、冲突和服务端错误。

#### Scenario: Empty page uses the success envelope
- **WHEN** 合法查询没有匹配记录
- **THEN** 系统返回 `200` 和统一成功信封，`data.items` 为空数组且分页字段仍存在

#### Scenario: Validation failure is field-addressable
- **WHEN** 组织写接口或审计筛选接口提交非法字段
- **THEN** 系统返回 `400 VALIDATION_ERROR`，`details` 仅包含安全的字段错误，不返回框架异常文本

#### Scenario: Authorization and conflict are distinguishable
- **WHEN** 用户无权操作资源，或请求违反唯一约束/逻辑删除状态冲突
- **THEN** 系统分别返回 `403 FORBIDDEN` 或 `409 CONFLICT`，调用方可据此决定停止重试或刷新资源
