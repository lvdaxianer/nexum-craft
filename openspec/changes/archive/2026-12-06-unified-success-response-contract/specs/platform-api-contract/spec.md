# Spec Delta

## ADDED Requirements

### Requirement: JSON success responses use one stable envelope

系统 SHALL 对所有带 JSON 响应体的成功请求返回 `code`、`message` 和 `data` 字段；原业务对象、数组或分页对象 SHALL 放入 `data`，HTTP 状态码继续表达 HTTP 层结果。

#### Scenario: Object success is wrapped
- **WHEN** 客户端成功创建、查询或更新一个 JSON 资源
- **THEN** 系统返回 JSON 对象，顶层包含 `code`、`message` 和 `data`，资源字段位于 `data` 内

#### Scenario: List and page success are wrapped
- **WHEN** 客户端成功请求列表或分页接口
- **THEN** 系统返回 JSON 对象，列表或分页结果位于 `data` 内，空列表也必须保持相同结构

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
