# Proposal

## Why

Skill 广场当前使用前端内存数据，上传、删除、审核和状态变更无法真正落库，也无法保存 Skill 包文件。平台需要把 Skill 资源纳入后端权限、审核、审计和文件存储闭环，避免未审核或未启用的资源被当作可用能力。

## What Changes

- 新增平台级 Skill 资源持久化模型和真实 REST API。
- 使用 Dinghai File Storage 的 local provider 保存 Skill 包文件。
- 新增“已审核”和“待审核”两个 Skill 广场 Tab。
- 新增 Skill 包上传、内容查看、审核通过、驳回、启用、停用、发布、下架和删除能力。
- 新增服务端同名校验：已启用资源不可覆盖，未启用资源允许覆盖，覆盖后重新进入待审核状态。
- 只有审核通过的 Skill 才能启用或发布为公共 Skill。
- 停用资源自动下架；删除要求资源已停用且已下架，并保留审计记录。
- 移除 Skill 广场的项目选择和项目引用操作，以及生产页面中的 Skill seed mock 数据。
- 补充统一错误码、分页查询、权限、审计、API 文档和前后端真实接口测试。

## Capabilities

### New Capabilities

- `platform/skill-marketplace`: 平台 Skill 资源的上传、持久化、审核、启用/停用、发布/下架、覆盖、删除和分页查询。

### Modified Capabilities

无。Skill API 复用现有平台统一错误响应契约，不改变现有平台 API 的通用要求。

## Impact

- Backend: 新增 `skill` 领域、Flyway migration、Dinghai 文件存储依赖和 `/api/v1/skills` REST API。
- Frontend: 重构 `frontend/src/modules/marketplace` 中的 Skill API、Pinia store、页面和交互测试。
- Documentation: 新增 `apis/skill-marketplace.md`，同步 `.env.example` 和 OpenSpec capability spec。
- Runtime: dev/test 使用 Dinghai local provider；Skill 元数据进入 PostgreSQL/H2，文件进入配置的本地存储根目录。
