# Tasks

## Task boundary and dispatch plan

- Module agent: `project-list-pagination-and-cleanup-owner`（主代理直接执行，原因是前后端共享分页契约且当前任务没有安全的 disjoint write scope）。
- Owned responsibility: 项目列表分页 API、项目列表前端状态/交互、接口文档、跨层测试，以及按名称前缀通过现有 API 清理压测项目。
- Allowed files/modules: `backend/src/main/java/com/nexumcraft/platform/project/**`、`backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java`、`backend/src/test/java/com/nexumcraft/platform/common/web/ApiResponseControllerContractTest.java`、`frontend/src/modules/project/**`、`frontend/src/mock/handlers/core.handlers.ts`、`frontend/src/api/mock-api.spec.ts`、`apis/project-management.md`、`apis/response-contract.md`、本 OpenSpec change 和本次设计/计划文档。
- Out of scope: 物理删除、批量删除公共接口、项目抽屉删除语义改造、工作区/会话模块重构、修改现有用户未提交改动。
- Dependencies: 现有 `PageResponse`、项目逻辑删除/归档服务、统一 API envelope、Element Plus `ElPagination`、当前项目权限隔离。
- Focused verification: `cd backend && mvn -q -Dtest=ProjectControllerTest#shouldReturnPagedProjectsWithFilters test`；`cd frontend && npm run test:unit -- --run src/modules/project/api.spec.ts src/modules/project/pages/ProjectListPage.spec.ts`。
- Broader verification: `cd backend && mvn -q -Dtest=ProjectControllerTest test`；`cd frontend && npm run test:unit -- --run src/modules/project`；`npm run typecheck`；`openspec validate project-pagination-and-cleanup --strict`。
- Handoff evidence: RED/GREEN 输出；前端 130 个测试文件、648 个测试和后端全量测试通过；typecheck 与 OpenSpec strict 校验通过；完整 API 文档；接口清理记录（668 个接口可见目标全部归档/删除）；PostgreSQL 只读复查 `Todo 浏览器压测%` 共 671 行且 671 行 `deleted=true`；浏览器刷新后显示进行中 2、已归档 1；`git diff` 审查结果和 per-task audit 记录。

## 1. 项目分页接口、页面状态与清理验收

- [x] 1.1 实现并验证项目分页业务模块：先在 `ProjectControllerTest`、项目 API/store/page 测试中覆盖默认 `size=10`、页码元数据、名称/归档组合筛选、权限隔离、越界参数、筛选重置、过期响应、刷新保留 DOM 和错误恢复；再修改 `ProjectRepository`、`ProjectManagementService`、`ProjectController`、项目 API/store/page，使 `GET /api/v1/projects` 返回统一分页结构且默认每页 10 条；同步更新 `apis/project-management.md` 的完整端点契约；运行后端项目测试、前端项目测试、类型检查和 OpenSpec 严格校验；最后通过现有接口清理所有名称以 `Todo 浏览器压测` 开头的项目（活动项目先归档、归档项目再删除），并用列表接口和数据库状态复查全部匹配记录已逻辑删除。

## Workflow follow-up

- 完成代码评审、后端/前端领域审查、TDD RED/GREEN、计划一致性审计和 per-task audit 后，标记 1.1 完成并创建任务提交。
- 将任务分支合并回 `develop`，通过 worktree closure gate 后归档本 OpenSpec change，并再次验证集成分支。
