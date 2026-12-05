# Spec Delta

## MODIFIED Requirements

### Requirement: API errors use a stable safe structure

系统 SHALL 以 HTTP 状态码表达类别，并在错误响应中返回机器可读的 `errorCode`、中文 `message` 和 `traceId`；初始化失败还 MUST 返回安全的失败检查点和可执行恢复动作，不得返回堆栈、框架异常类名、数据库细节或敏感数据。

#### Scenario: Validation error identifies invalid input

- **WHEN** 客户端提交缺失、格式错误或超出范围的参数
- **THEN** 系统返回 400 及稳定错误码，并在安全的 `details` 中标识字段问题

#### Scenario: Authentication and authorization errors are distinguishable

- **WHEN** 请求缺少有效身份或身份没有目标操作权限
- **THEN** 系统分别返回未认证或无权限的 HTTP 状态和错误码

#### Scenario: Unexpected failure is sanitized

- **WHEN** 服务内部发生未预期异常
- **THEN** 系统返回通用服务端错误、可关联的 traceId 和安全提示，不暴露内部异常信息

#### Scenario: Provisioning failure identifies a recovery point

- **WHEN** 项目初始化的某个检查点失败
- **THEN** 响应返回初始化状态、失败检查点和“重试或补偿”的恢复提示，且不把资源标记为 READY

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

## ADDED Requirements

### Requirement: Creation APIs accept and replay idempotency keys

系统 SHALL 要求项目初始化及其子资源创建入口支持受限长度的幂等键，并对相同请求重放原结果、对不同请求返回冲突。

#### Scenario: Replay a completed creation request

- **WHEN** 客户端使用相同幂等键和相同请求体重试已完成的项目创建
- **THEN** 系统返回原项目、工作区和会话入口，不重复执行创建副作用

#### Scenario: Reject an idempotency key with a different request

- **WHEN** 客户端使用已存在的幂等键提交不同请求体
- **THEN** 系统返回 `IDEMPOTENCY_CONFLICT`，且不改变原请求状态
