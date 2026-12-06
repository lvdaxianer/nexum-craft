# Tasks

## 1. 项目归档生命周期端到端实现

- [x] 1.1 **归档生命周期实现与验证**：模块 agent `project-archive-lifecycle` 负责项目/工作区归档状态、数据库迁移、后端 API 与服务端写入/进入保护、前端项目页“设置 → 归档管理”入口、mock 和相关测试；允许修改 `backend/src/main/**`、`backend/src/test/**`、`backend/src/main/resources/db/migration/**`、`frontend/src/modules/project/**`、`frontend/src/components/navigation/**`、`frontend/src/mock/**`、`frontend/src/modules/session/**`、`frontend/src/modules/workspace/**`、`frontend/src/**/*.spec.ts`、`apis/project-management.md` 及本变更目录；不得实现项目永久删除、不得修改无关模块或引入新依赖；依赖现有项目/工作区持久化与统一错误响应；聚焦验证为 `mvn -q -Dtest=ProjectControllerTest,WorkspaceControllerTest test` 与 `npm run test:unit -- src/modules/project/pages/ProjectListPage.spec.ts src/modules/project/components/ProjectDrawer.spec.ts src/modules/project/stores/project.store.spec.ts`； broader 验证为 `mvn -q test`、`npm run typecheck`、`npm run test:unit`、`openspec validate project-archive-management --strict`；交接证据须包含级联归档、项目独立恢复、工作区恢复前置校验、设置下拉入口、失败反馈的测试结果和变更文件清单。

  执行方式：主 agent 直接执行。该任务同时修改项目服务、工作区服务、会话进入边界和项目页交互，文件与状态高度耦合；拆分实现 agent 会产生共享写集和合并风险，不具备安全的并行边界。

## Workflow follow-up

- 完成 RED/GREEN、broader verification、plan-implementation consistency audit、`code-review-spec`、前端交互与后端可靠性审查、per-task audit 后标记任务完成并提交。
- 使用 `openspec verify project-archive-management`（或等价验证流程）确认实现覆盖全部规范，再执行最终审计与归档。
