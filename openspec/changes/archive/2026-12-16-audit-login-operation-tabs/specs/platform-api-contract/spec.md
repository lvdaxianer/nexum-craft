# Spec Delta

## MODIFIED Requirements

### Requirement: JSON success responses use one stable envelope

系统 SHALL 对所有带 JSON 响应体的成功请求返回 `code`、`message` 和 `data` 字段；审计分页和详情数据位于 `data` 内，并返回后端统一生成的日志类型、中文动作、中文对象、结果和受控请求元数据。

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
