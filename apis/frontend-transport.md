# 前端 API Transport 契约

## 目的

前端页面和 Pinia store 只依赖 `ApiClient` 与业务 API 方法，不直接依赖
Mock handler 或浏览器 `fetch`。当前原型使用 `mockApiTransport`，后续接入
Spring Boot 时只替换 `ApiTransport` 实现，页面状态模型保持不变。

## 当前与后续切换点

| 位置 | 当前实现 | 真实接口阶段的切换要求 |
| --- | --- | --- |
| `frontend/src/api/index.ts` | `new ApiClient(mockApiTransport)` | 改为注入 HTTP transport，业务 API 文件不改路径调用方式 |
| `frontend/src/api/client.ts` | 统一封装 GET/POST/PUT/PATCH/DELETE | HTTP transport 负责序列化 body、拼接 query、解析状态码 |
| API 路径 | 使用 `/auth/login`、`/organization/users` 等业务相对路径 | HTTP transport 统一添加 `/api/v1`，禁止各业务模块重复拼接 |
| 认证 | Mock 仅返回演示 token，当前页面 store 只持久化用户摘要 | 真实 transport 需要从登录响应保存 token，并为受保护请求注入 `Authorization: Bearer <token>` |
| 错误 | Mock 直接抛出 `ApiError` | HTTP transport 将 `{ errorCode, message, traceId, details }` 映射为 `ApiError(status, code, message)`，保留 traceId 供诊断 |

## 字段语义归一化

真实后端使用 Java `Long` 主键，页面模型使用字符串主键。归一化必须发生在
API 模块边界，不能把数值 ID 直接写入页面状态。

| 后端字段 | 页面字段 | 处理方式 |
| --- | --- | --- |
| `LoginResponse.user.id` | `AuthUser.id` | `String(id)` |
| `UserSummary.displayName` | `AuthUser.name` | 直接映射 |
| `UserSummary.roleNames[0]` | `AuthUser.roleName` | 取首个角色；空数组映射为空字符串 |
| `DepartmentResponse.id` | `Department.id` | `String(id)` |
| `DepartmentResponse.children[]` | `Department.children[]` | 每个子部门 ID 转字符串 |
| `UserResponse.id`、`departmentId` | `OrganizationUser.id`、`departmentId` | 分别转字符串 |
| `RoleResponse.id` | `OrganizationRole.id` | `String(id)` |

已实现的归一化入口：

- `frontend/src/modules/auth/api.ts`：`normalizeAuthUser`
- `frontend/src/modules/organization/api.ts`：部门、用户、角色分页归一化

角色的 `code`、`description`、`builtIn`，部门的 `parentId`、`sortOrder` 以及
用户的完整 `roleNames` 暂由页面模型保留在后端响应层，当前原型页面只消费
展示字段。后续打开角色编辑、权限矩阵或组织树排序时，再扩展页面模型，不应
绕过 API 边界直接读取原始响应。

## 分页与请求方法

前端和后端都使用 `page`、`pageSize` 查询参数，响应都使用
`items`、`page`、`pageSize`、`total`、`totalPages`。后端分页上限由服务端
强制，HTTP transport 不应在前端复制权限或范围判断。

管理员禁用用户接口使用 `PATCH /api/v1/admin/users/{userId}/status`，因此
`ApiMethod` 和 `ApiClient` 已包含 `PATCH`。资源 ID 必须放在 path，状态等资源
数据放在 body。

## 本阶段边界

本阶段完成 Mock 与真实响应的字段语义审计、必要的 API 边界归一化和切换说明，
没有实现真实 HTTP transport、token 刷新或页面管理写入动作。这些内容属于后续
接口接入阶段，接入时应以本文档和 `apis/auth.md`、`apis/organization.md`
为共同契约。
