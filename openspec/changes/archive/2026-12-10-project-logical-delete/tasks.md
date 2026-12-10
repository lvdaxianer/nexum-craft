# Tasks

## Task 1: OpenSpec 变更与项目软删除持久化基础

- [x] **T1** **项目逻辑删除持久化基础**：模块 agent `project-logical-delete-persistence` 负责本 change 的 proposal/spec/design/tasks、V27 迁移、`ApiErrorCode`、`ProjectConfiguration`、`ProjectRepository` 及 `ProjectControllerTest` 的 RED 测试；允许修改 `openspec/changes/project-logical-delete/**`、`backend/src/main/resources/db/migration/V27__project_logical_delete.sql`、`backend/src/main/java/com/nexumcraft/platform/common/api/ApiErrorCode.java`、`backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectConfiguration.java`、`backend/src/main/java/com/nexumcraft/platform/project/repository/ProjectRepository.java`、`backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java` 以及仓储调用点所需的项目服务文件；不得实现 Prompt/Skill 模板、项目换绑、前端删除入口或物理清理；依赖现有项目归档实体和统一错误响应；聚焦验证为 `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest test`，broader 验证为 `mvn -q -f backend/pom.xml -DskipTests compile` 与 `openspec validate project-logical-delete --strict`；交接证据须包含 RED 失败原因、迁移版本 V27、仓储过滤和未归档删除拒绝测试结果。

  执行方式：主 agent 直接执行。任务同时修改迁移、JPA 实体、共享仓储接口及多个调用点，并与同一 `ProjectControllerTest` 编译上下文耦合；拆分实现 agent 会产生共享写集和合并风险，不具备安全的并行边界。

  Per-task audit：通过。RED 为 `ProjectConfiguration.isDeleted()` 缺失；GREEN 为 `ProjectControllerTest`；受影响模块 targeted test、`mvn -q -DskipTests compile`、`git diff --check` 和 `openspec validate project-logical-delete --strict` 均退出码 0。实现范围仅覆盖 V27、逻辑删除基础边界及仓储过滤，未引入 Prompt/Skill 模板换绑。

## Task 2: 后端逻辑删除服务与只读边界

- [x] **T2** **后端删除边界**：模块 agent `project-logical-delete-service` 负责 `ProjectManagementService`、`ProjectProvisioningService` 的逻辑删除与未删除查询边界、重复删除/重试行为测试和项目管理 API 文档更新；不得修改前端，不得实现模板换绑；依赖 T1 的 V27 字段与仓储方法；聚焦验证为 `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest,WorkspaceControllerTest test`，broader 验证为 `mvn -q -f backend/pom.xml test`、API 文档覆盖检查和 OpenSpec 严格校验。

  执行方式：主 agent 直接执行。任务与 T1 共享 `ProjectControllerTest`、项目删除服务和仓储过滤边界，且 API 文档与实现需同步审阅；拆分实现会造成共享写集和测试时序风险，不具备安全的并行边界。

  Per-task audit：通过。RED 在删除后读取初始化状态时得到 `200`（缺少已删除项目边界）；GREEN 为 `ProjectControllerTest,WorkspaceControllerTest`；受影响模块 targeted test、项目相关 broader targeted test、`mvn -q -DskipTests compile`、`git diff --check` 和 `openspec validate project-logical-delete --strict` 均退出码 0。API 文档已覆盖认证、前置条件、204 响应、错误码、幂等重试和 curl 示例；未修改前端，未引入模板换绑。

## Task 3: 前端归档管理删除入口与状态同步

- [x] **T3** **归档项目删除交互**：模块 agent `project-logical-delete-frontend` 负责项目 API、Store、`ProjectDrawer` 删除确认、加载/失败反馈及 Vitest；不得实现项目模板选择或 Prompt 广场；依赖 T2 的 `DELETE /api/v1/projects/{id}` 契约；聚焦验证为 `cd frontend && npm run test:unit -- src/modules/project/stores/project.store.spec.ts src/modules/project/components/ProjectDrawer.spec.ts`，broader 验证为 `npm run typecheck` 与 `npm run test:unit`。

  执行方式：主 agent 直接执行。任务同时修改项目 API、Pinia Store、抽屉组件、共享 Mock 路由和对应测试，且组件测试与 Store 测试共享 Mock 数据生命周期；拆分实现会产生共享写集和时序风险，不具备安全的并行边界。

  Per-task audit：通过。RED 先因 `deleteProject` 未定义、删除入口不存在而失败；GREEN 为聚焦 15/15 测试；`npm run typecheck` 与全量 `npm run test:unit`（52 个文件、196 个测试）均退出码 0，`git diff --check` 通过。实现仅覆盖已归档项目逻辑删除的前端入口、缓存同步和失败反馈，未实现模板选择、Prompt 广场或项目中途换绑。

## Task 4: 全量回归与规格校验

- [x] **T4** **端到端回归**：模块 agent `project-logical-delete-verification` 负责复核计划实现一致性、更新本 tasks 清单并执行后端/前端全量验证和 OpenSpec 严格校验；不得引入新行为或模板换绑；聚焦验证为 `mvn -q -f backend/pom.xml test`、前端 `typecheck/test:unit/build` 和 `openspec validate project-logical-delete --strict`。

  执行方式：主 agent 直接执行。任务是跨后端迁移、API、前端 Store/组件和文档的集成回归，验证命令共享同一工作树状态，不具备安全的拆分边界。

  Per-task audit：通过。后端 `mvn -q -f backend/pom.xml test`（269 tests）通过；前端 `npm run typecheck`、`npm run test:unit`（52 个文件、196 个测试）和 `npm run build` 通过；`openspec validate project-logical-delete --strict` 与 `git diff --check` 通过。仅同步迁移版本断言 26→27，未引入额外行为、模板换绑或中途换绑功能。
