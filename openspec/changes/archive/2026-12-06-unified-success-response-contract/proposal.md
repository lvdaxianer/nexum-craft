# Proposal

## Why

当前后端成功响应直接返回业务对象、数组或分页对象，而错误响应使用另一套字段，导致前端无法按同一契约判断成功结果、读取数据和处理空响应。统一成功响应结构可以让真实 HTTP API 与前端 transport 的边界稳定，并降低新增接口时的联调歧义。

## What Changes

- **BREAKING** 为所有 JSON 成功响应提供统一的 `code`、`message`、`data` 结构。
- 列表、分页、对象和创建响应统一将原业务返回值放入 `data`；`204 No Content` 删除响应及文件流、SSE/代理流响应保持协议语义不变。
- 前端 HTTP transport、业务 API 类型、Mock transport 和页面/store 调用统一消费 `data`，错误响应继续使用 `errorCode`、`message`、`traceId`、`details`。
- 为响应包装、空集合、空数据、204 和错误兼容边界补充后端与前端契约测试，并更新接口文档。

## Capabilities

### New Capabilities

### Modified Capabilities

- `platform-api-contract`: 增加成功 JSON 响应的统一包裹契约，并明确不适用于 204、文件流和事件流。

## Impact

- 后端 Spring MVC JSON Controller 返回类型、统一响应模型与相关测试。
- 前端 `HttpApiTransport`、业务 API DTO 类型、Mock API 和依赖响应形状的 stores/pages。
- `apis/` 下按业务模块维护的 REST API 文档及统一前后端联调契约。
- 这是一个公共 API breaking change，需要同步发布前后端，不能只修改单个列表接口。
