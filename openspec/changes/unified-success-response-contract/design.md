# Design

## Context

当前 Spring MVC Controller 直接序列化业务 DTO、`List` 或 `PageResponse`；错误由 `GlobalExceptionHandler` 统一生成 `ApiErrorResponse`。前端 `HttpApiTransport` 目前直接把成功 JSON 作为业务类型返回，因此项目列表和工作区列表在浏览器中显示为裸数组。详见 proposal.md 与 `specs/platform-api-contract/spec.md`。

## Goals / Non-Goals

**Goals:**

- 在后端建立可复用的泛型成功响应模型，统一所有 JSON 成功接口的顶层字段。
- 在一个明确的 Web 边界完成包装，避免在每个 service 或 DTO 中重复嵌套。
- 让真实 HTTP、Mock 和前端业务 API 使用同一个业务数据类型。
- 保持现有 HTTP 状态码、错误响应、204、文件流和事件/代理流语义。

**Non-Goals:**

- 不把错误响应改名为 `success/data/code`；错误仍使用现有安全错误契约。
- 不改数据库、鉴权、业务状态机或资源字段。
- 不为流式响应引入 JSON 包装，也不兼容地同时返回裸成功体和包装成功体。

## Decisions

### 统一顶层模型

新增 `ApiResponse<T>`，字段固定为 `code`、`message`、`data`。成功 code 使用稳定的 `OK`，message 使用安全、简短的中文默认消息；不额外添加 `success` 布尔字段，避免同时维护可由 HTTP 状态码和 code 推导的重复状态。

### 在 Controller 返回边界包装

优先修改 JSON Controller 的返回类型，在返回前构造 `ApiResponse<T>`。这样响应契约显式可读、Spring 泛型序列化可预测，且不会影响 service 层返回领域 DTO。`ResponseEntity` 保留原 HTTP 状态，只把 body 改为 `ApiResponse<T>`。

### 保留非 JSON 语义

`204 No Content` 删除接口保持空 body；`StreamingResponseBody`、SSE 和透明 Runtime bridge 继续直接写流。统一包装只适用于带 JSON body 的成功 endpoint。

### 前端一次解包

`HttpApiTransport` 在确认成功 JSON 包含 `data` 后返回 `payload.data`，业务 API 类型继续表达业务对象/列表，而不是把 `{ code, message, data }` 传播到每个页面。Mock transport 直接产出相同的业务数据类型；错误解析路径不变。

### 文档和测试以契约为准

后端公共 Controller 测试验证顶层包装和边界响应；前端 transport/API 测试验证解包、空集合、null 和 204。`apis/` 文档的通用约定和实际端点示例同步改为包装结构。

## Risks / Trade-offs

- [Breaking change] 旧前端或外部调用方读取裸 JSON 字段会失败 → 前后端同步发布，并在接口文档明确迁移；本仓库前端集中在 transport 解包。
- [覆盖遗漏] 新增 Controller 可能继续返回裸 JSON → 通过全量 Controller 搜索、响应契约测试和 API 文档检查确认覆盖。
- [空数据误判] `data: null` 与 204 的语义不同 → transport 保留 null，204 仍返回 null，并由业务 API/测试区分 HTTP 状态边界。
- [流响应破坏] 全局 advice/AOP 包装流响应可能损坏下载或事件流 → 不使用全局 ResponseBodyAdvice，按 Controller JSON 返回类型显式包装。
