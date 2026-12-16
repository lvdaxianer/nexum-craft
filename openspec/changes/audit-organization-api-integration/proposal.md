# Proposal

## Why

管理后台的操作记录仍由前端本地种子数据渲染，Token 页面虽然存在查询适配但真实 Runtime 用量链路未形成可验证闭环；组织管理页面的查询参数、权限数据和写操作也没有完整接入，导致页面出现空统计或“参数校验失败”。

现在需要把审计、Token 用量和组织管理统一接入平台真实 API，让管理员能够看到当前用户真实 Token 消耗、全平台关键操作记录，并可靠维护用户、部门、角色和权限。

## What Changes

- 新增审计记录分页查询接口，支持关键词、结果筛选、详情读取和平台范围隔离，并接入现有 `audit_logs` 全部关键操作来源。
- 完成 Nexum Runtime `run.usage` 事件到 Token 用量接收、幂等落库、当前用户按日/月/年聚合和项目排行的真实链路。
- 修复 Token 统计页面的真实 HTTP 参数、日期时区、空数据、错误和刷新状态处理，移除生产页面对本地统计数据的依赖。
- 补齐组织管理查询和写操作：用户创建、状态切换、角色分配、角色权限配置、部门和角色的新增/编辑/逻辑删除。
- 为部门、角色及其关联数据增加逻辑删除边界，避免历史组织关系和审计记录被物理删除。
- 修复组织列表分页参数、UUID/响应结构和权限错误映射，确保人员、角色和部门页面使用真实服务端数据。
- 更新 `apis/audit.md`、`apis/organization.md` 及相关 OpenSpec，补充新增/修改接口的请求、响应、错误、权限和 curl 示例。
- 增加后端 Controller/Service/Repository/迁移测试、Runtime 上报测试、前端 API/store/page 测试和真实 HTTP 联调验证。
- 强制所有非测试前端运行时使用真实 HTTP transport；Mock 仅允许在显式测试模式中启用，禁止通过环境变量让正常浏览器页面回退到本地演示数据。

## Capabilities

### New Capabilities

- `platform/audit-log-query`: 提供平台范围内可筛选、分页、可追踪的关键操作审计查询。
- `platform/organization-management`: 扩展组织目录为完整的用户、部门、角色、权限管理，并保留逻辑删除和审计边界。

### Modified Capabilities

- `platform/token-usage-audit`: 将 Token 统计从已有契约补齐为可验证的 Runtime 真实上报和前端真实 HTTP 闭环。
- `organization/access-control`: 增加部门、角色生命周期管理及逻辑删除约束，保持平台隔离和权限校验。
- `platform-api-contract`: 为新增的审计、组织写接口补充稳定的分页、错误、认证、授权和空结果契约。

## Impact

- 后端：`audit`、`organization`、`common`、数据库迁移和现有审计写入服务。
- 前端：`modules/audit`、`modules/organization`、真实 HTTP API adapter、store、页面表单与错误状态。
- Runtime：`nexum-runtime/plugins/token-usage` 的上报配置与集成验证。
- 文档：`apis/audit.md`、`apis/organization.md`、`docs/superpowers/specs/` 和 OpenSpec capability specs。
- 数据库：新增组织逻辑删除字段/约束和必要索引；不删除历史审计或 Token 用量数据。
