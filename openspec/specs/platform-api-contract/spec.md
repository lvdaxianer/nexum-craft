# platform-api-contract Specification

## Purpose
为前端、内部服务和未来 Nexum Bridge 调用方提供稳定、可诊断且不泄露内部细节的 HTTP 契约，使不同业务模块能够一致处理校验、认证、授权、冲突和服务异常。

## Requirements

### Requirement: JSON success responses use one stable envelope

系统 SHALL 对所有带 JSON 响应体的成功请求返回 `code`、`message` 和 `data` 字段；原业务对象、数组或分页对象 SHALL 放入 `data`，HTTP 状态码继续表达 HTTP 层结果。审计分页和详情数据位于 `data` 内，并返回后端统一生成的日志类型、中文动作、中文对象、结果和受控请求元数据。

#### Scenario: Audit tabs consume stable fields

- **WHEN** 前端请求登录或操作审计分页
- **THEN** `data` 中的记录包含可直接展示的 `auditType`、`actionLabel`、`targetTypeLabel`、`targetName`、`actorAccount` 和 `clientIp` 字段

#### Scenario: Object success is wrapped

- **WHEN** 客户端成功创建、查询或更新一个 JSON 资源
- **THEN** 系统返回 JSON 对象，顶层包含 `code`、`message` 和 `data`，资源字段位于 `data` 内

#### Scenario: List and page success are wrapped

- **WHEN** 客户端成功请求列表或分页接口
- **THEN** 系统返回 JSON 对象，列表或分页结果位于 `data` 内，空列表也必须保持相同结构

#### Scenario: Empty-filter page queries remain successful

- **WHEN** 客户端使用合法分页参数请求不带可选筛选条件的审计列表
- **THEN** 系统返回 2xx 的统一分页成功响应，不得因数据库对空筛选参数的类型处理失败而返回 500

#### Scenario: No-content and streaming responses keep their media semantics

- **WHEN** 成功接口返回 `204 No Content`、文件流、SSE 或透明代理流
- **THEN** 系统不强行添加 JSON 包装，调用方按对应 HTTP 媒体和状态处理

### Requirement: Frontend transport consumes the success envelope

前端真实 HTTP transport 和 Mock transport SHALL 对成功 JSON 响应统一解包为业务 API 约定的数据类型；错误响应 SHALL 继续依据 `errorCode`、`message`、`traceId` 和 `details` 处理。

#### Scenario: HTTP business API receives wrapped data
- **WHEN** 后端返回合法的成功包装响应
- **THEN** 业务 API 方法向页面和 store 返回 `data`，调用方无需重复读取包装字段

#### Scenario: Empty and no-content responses remain distinguishable
- **WHEN** 成功响应的 `data` 为空集合、`data` 为 null 或 HTTP 状态为 204
- **THEN** 前端分别保留空集合、空数据和无响应体语义，不把它们误判为错误

### Requirement: API errors use a stable safe structure

系统 SHALL 以 HTTP 状态码表达类别，并在错误响应中返回机器可读的 `errorCode`、中文 `message` 和 `traceId`；不得返回堆栈、框架异常类名、数据库细节或敏感数据。

#### Scenario: Validation error identifies invalid input
- **WHEN** 客户端提交缺失、格式错误或超出范围的参数
- **THEN** 系统返回 400 及稳定错误码，并在安全的 `details` 中标识字段问题

#### Scenario: Authentication and authorization errors are distinguishable
- **WHEN** 请求缺少有效身份或身份没有目标操作权限
- **THEN** 系统分别返回未认证或无权限的 HTTP 状态和错误码

#### Scenario: Unexpected failure is sanitized
- **WHEN** 服务内部发生未预期异常
- **THEN** 系统返回通用服务端错误、可关联的 traceId 和安全提示，不暴露内部异常信息

### Requirement: Requests carry trace context

系统 SHALL 接受格式合法且长度受限的外部 traceId，否则生成新的 traceId；请求完成后必须清理请求上下文，并在错误响应中返回本次请求的 traceId。

#### Scenario: Valid incoming trace id is echoed
- **WHEN** 请求携带合法的 traceId
- **THEN** 系统在错误响应中返回相同 traceId

#### Scenario: Invalid incoming trace id is replaced
- **WHEN** 请求携带空值、超长或包含不允许字符的 traceId
- **THEN** 系统生成新的 traceId 并使用新值完成本次请求关联

#### Scenario: Trace context does not leak between requests
- **WHEN** 一个请求完成后紧接着处理另一个不带 traceId 的请求
- **THEN** 第二个请求不会复用第一个请求的 traceId

### Requirement: Protected APIs enforce bounded input and content types

系统 SHALL 对 JSON 请求体、查询参数、分页参数和枚举值执行服务端校验，并对列表接口设置最大页大小；不符合契约的请求不得进入业务写入逻辑。

#### Scenario: Unsupported content type is rejected
- **WHEN** 写入接口提交非支持的媒体类型
- **THEN** 系统返回稳定的参数错误且不改变数据

#### Scenario: Oversized page request is bounded
- **WHEN** 客户端请求超过上限的列表页大小
- **THEN** 系统拒绝该参数或按明确契约返回校验错误，不执行无界查询
