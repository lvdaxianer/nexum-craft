# Tasks

- [x] 1. 实现项目资料专用 PATCH 契约并覆盖前后端保存、校验、配置保留和错误恢复行为
  - [x] 1.1 增加 OpenSpec 规格、后端 DTO/Controller/Service/领域更新边界和 API 文档
  - [x] 1.2 先写并验证后端与前端聚焦失败测试，再实现 metadata PATCH 请求链路
  - [x] 1.3 更新 mock HTTP handler、类型检查、构建和相关测试
  - [x] 1.4 完成代码审查、OpenSpec 校验、全量验证并记录运行时保存结果

## Task boundary and dispatch record

- 模块执行者：项目资料保存链路维护者（主代理直接执行）。
- 责任范围：`ProjectController`、项目管理 Service/Domain/DTO、`apis/project-management.md`、项目 API/store/mock 及对应测试。
- 不在范围：项目创建/完整配置 PUT 契约、模型管理、数据库迁移、归档业务语义改造。
- 依赖：现有认证、平台隔离、项目归档边界、名称唯一性、统一错误包和项目审计机制。
- 直接执行回退理由：本任务同时修改同一 Controller、Service、前端 store 和共享 mock 路由；拆分代理会产生重叠写入和契约漂移，单代理更安全且便于保持请求/响应一致。
- 聚焦验证：`mvn -q -Dtest=ProjectControllerTest#shouldUpdateOnlyProjectMetadataWithoutRevalidatingExistingConfiguration+shouldRejectInvalidOrConflictingProjectMetadata+shouldRejectMetadataUpdateForArchivedProject test`；`npm run test:unit -- --run src/modules/project/stores/project.store.spec.ts src/modules/project/components/ProjectDrawer.spec.ts`。
- broader 验证：`mvn -q test`；`npm run test:unit`；`npm run typecheck`；`npm run build`；`openspec validate project-metadata-save-contract-fix --strict`。
- API 文档边界：`ProjectController` 的 `PATCH /api/v1/projects/{id}/metadata` 归属 `apis/project-management.md`，并核对 Controller 覆盖表和端点章节。

## Per-task audit

- 结果：通过。
- 范围：仅项目资料 PATCH 链路、对应测试、API 文档和本次 OpenSpec 变更；未修改完整 PUT、模型管理或数据库迁移。
- TDD：后端 PATCH 测试先以 404 失败，前端契约测试先因仍发送 PUT/全量字段失败，随后 GREEN。
- 域审查：通过 `backend-reliability-guidelines`、`frontend-interaction-guidelines`、`rest-api-documentation` 和 `code-review-spec`；认证/平台隔离、归档边界、事务、审计、稳定错误、配置保留、busy/失败恢复均有证据。
- 验证：后端聚焦与全量测试、前端聚焦与全量单测、typecheck、build、OpenSpec strict、git diff check 均通过。
- API 文档：`ProjectController` → `apis/project-management.md` 覆盖表和 PATCH 端点章节已更新。
- 风险结论：无未解决的必须修复或应该修复问题；构建仅保留既有大 chunk 警告。
