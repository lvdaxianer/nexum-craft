# Proposal

## Why

当前业务表使用 PostgreSQL `BIGINT IDENTITY` 作为生成型主键，主键只能由数据库单点分配，且会把资源标识暴露为可枚举的短整数。云端工作场景需要跨请求、Runtime 重启和未来服务拆分稳定传递资源标识，因此现在统一切换到可分布式生成、按时间有序的 UUIDv7。

## What Changes

- **BREAKING** 将所有业务实体的生成型主键从 `BIGINT IDENTITY` 迁移为 PostgreSQL 原生 `uuid`，由应用生成 UUIDv7。
- **BREAKING** 将实体之间的内部外键、仓储查询参数、服务参数、控制器路径变量和 JSON 响应中的内部资源 ID 统一为 UUID 字符串语义。
- 新增 UUIDv7 生成器，保证 UUID 包含 Unix 毫秒时间并在同一 JVM 内保持单调排序。
- 新增一次性 Flyway 数据迁移：为已有记录生成 UUIDv7、同步所有内部外键、重建主键/外键/索引和唯一约束，保留业务数据及关联关系。
- 保留版本号、事件序号、资源版本、文件大小、延迟等数值字段；保留外部 Nexum `session_id`、业务 `workspace_id` 字符串和审计 `target_id` 字符串语义。
- 更新前端 API 类型和 ID 处理，按字符串传递 UUID，避免 JavaScript 数字精度和旧的正数校验假设。
- 增加 UUIDv7 位布局、单调性、迁移数据完整性、API 序列化和跨模块关联的测试。

## Capabilities

### New Capabilities

- `platform/ordered-identifiers`: 平台内部生成型资源使用可分布式生成且按时间有序的 UUIDv7 标识。

### Modified Capabilities

- `platform-api-contract`: 内部资源标识由数值 ID 改为 UUID 字符串，并保持错误、分页和平台隔离契约。
- `organization/access-control`: 部门、用户、角色、权限及关系接口使用不可枚举的稳定 UUID 标识。
- `project-model-binding`: 项目和模型绑定接口使用 UUID 标识。
- `workspace-resource-management`: 项目、工作区、任务和快照接口使用 UUID 标识。
- `platform/runtime-persistence`: 平台持久化表及跨 Runtime 恢复记录使用 UUID 主键和外键。

## Impact

- 影响 `backend` 的 JPA 实体、仓储、服务、控制器、响应 DTO、测试和 Flyway migration。
- 影响 `frontend` 的 API 类型、路由参数、请求体和假数据适配。
- 影响 PostgreSQL 已有数据库结构；迁移必须在应用停写窗口或兼容部署窗口执行，并在执行前完成备份/恢复核验。
- 不新增第三方 UUID 库；UUIDv7 由 Java 21 应用代码生成，PostgreSQL 只保存和索引 `uuid` 类型。
