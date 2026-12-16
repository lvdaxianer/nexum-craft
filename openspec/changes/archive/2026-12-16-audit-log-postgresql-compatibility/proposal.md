# Proposal

## Why

审计记录真实接口在 PostgreSQL 开发环境中因空筛选参数的类型推断失败返回 500，导致管理员页面直接显示“服务暂时不可用”。审计列表默认加载必须在 PostgreSQL 与 H2 环境保持一致可用。

## What Changes

- 修正审计日志分页查询对空关键字和结果筛选的参数处理，避免 PostgreSQL 将空参数解析为 `bytea`。
- 增加默认无筛选查询的回归测试，覆盖真实仓储查询路径。
- 保持现有认证、平台隔离、分页和统一错误响应契约不变。

## Capabilities

### New Capabilities

- `platform/audit-log-query`: 提供可在支持的数据库环境中稳定执行的审计日志分页查询。

### Modified Capabilities

- `platform-api-contract`: 审计分页接口在合法空筛选条件下必须返回成功分页响应，而不是数据库异常。

## Impact

- 影响 `backend/src/main/java/com/nexumcraft/platform/audit/repository/AuditLogRepository.java` 及其查询服务测试。
- 影响审计页首次加载和重试时的真实 HTTP 行为。
- 不新增依赖、不修改公开路由、不改变数据表结构或权限边界。
