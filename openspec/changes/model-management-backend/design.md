# Design

## Scope

本变更只打通模型管理真实闭环。模型是私有化平台级资源，由 `nexum.platform-id` 作为数据隔离边界；项目和工作区在后续功能中通过模型摘要引用平台配置。本轮不实现项目级模型授权、模型推理调用或 Nexum Agent 会话编排。

## Backend architecture

- `model/domain/ModelConfiguration`: 保存模型摘要、类型、上下文、能力标签、启停和默认状态，并继承平台实体的 `platformId`。
- `model/repository/ModelConfigurationRepository`: 提供平台范围查询、模型标识唯一查询、同类型默认模型查询和启用模型查询。
- `model/service/ModelManagementService`: 负责输入归一化、服务端校验、事务边界、默认切换、并发冲突和审计事件。
- `model/web/ModelController`: 只负责 HTTP 参数绑定和 DTO 转换，返回现有统一错误结构。
- `V6__model_management.sql`: 创建模型表、平台/类型/标识索引和同类型默认的唯一约束。

服务端使用 `@Transactional` 保证变更原子性。设置默认模型时先锁定同平台同类型的默认记录并取消旧默认，再设置目标模型；数据库唯一约束作为最终并发兜底。默认模型停用、删除和把当前默认模型改为其他类型均被拒绝。

## API contract

- `GET /api/v1/models`：支持 `keyword`、`type`、`enabled`、`page`、`pageSize`。
- `POST /api/v1/models`：创建模型。
- `PUT /api/v1/models/{modelId}`：编辑允许字段。
- `DELETE /api/v1/models/{modelId}`：删除非默认模型。
- `POST /api/v1/models/{modelId}/default`：设置同类型默认模型。
- `POST /api/v1/models/{modelId}/enabled`：启停非默认模型。

所有接口复用现有 `ApiErrorResponse`、`PageResponse`、traceId、Bearer 会话和 `platform:user:manage` 权限边界。成功响应不包含 Key 字段；错误响应只返回稳定错误码、中文消息、traceId 和安全 details。

## Frontend integration

新增 marketplace model API 模块，统一把后端响应转换为现有 `ModelRecord`。Pinia store 负责列表加载和写操作状态，页面继续负责右侧抽屉、表单展示、确认删除和用户提示。`VITE_API_MODE=mock` 时保留现有 Mock handler；`VITE_API_MODE=http` 时调用 Spring Boot。

## Reliability and observability

- 所有写操作在服务端做白名单字段绑定和校验，不信任前端默认状态。
- 查询有 page/pageSize 上限，查询按平台和筛选索引执行。
- 写操作发生业务拒绝时记录 WARN；未预期异常由全局异常边界统一记录 ERROR，不记录请求体、Key 或 token。
- 创建、编辑、启停、设默认、删除写入现有 `audit_logs`，保存 actor、target、action、result、traceId 和脱敏详情。
- Flyway migration 可在 H2 测试配置和 PostgreSQL 生产配置下启动验证。
