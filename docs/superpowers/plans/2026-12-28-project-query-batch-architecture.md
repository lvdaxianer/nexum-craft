# Project Query Batch Architecture Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Execute this plan task-by-task with TDD checkpoints and keep the OpenSpec task checklist synchronized.

**Goal:** 将项目入口改造成“卡片列表、独立汇总、懒加载详情”三个读取边界，并保证卡片列表的关联数据使用批量查询后在内存组装，而不是按项目循环查库。

**Architecture:** 后端项目列表先分页查询项目，再对当前页项目 ID 执行一次工作区聚合查询并建立 `projectId -> count` 映射；项目汇总使用独立聚合接口；模型、模板、仓库和工作区明细只留在详情层按需读取。前端入口并行加载 cards/summary，两个请求拥有独立状态和重试；平台布局只维持常驻会话监控。

**Tech Stack:** Spring Boot 3.5 / Spring Data JPA / Java 21；Vue 3 / Pinia / TypeScript / Vitest；Maven、npm、OpenSpec。

---

## Task 1: Backend project read boundaries and batch assembly

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/web/ProjectController.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectManagementService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/repository/WorkspaceRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/repository/ProjectRepository.java`
- Create or modify: project card and project summary response DTOs under `backend/src/main/java/com/nexumcraft/platform/project/web/`
- Modify: `backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java`
- Create or modify: `backend/src/test/java/com/nexumcraft/platform/project/service/ProjectManagementServiceTest.java`
- Modify: `apis/project-management.md`

- [ ] 1.1 Add a service-level RED test with two visible projects that stubs one grouped workspace-count result and verifies exactly one association query, zero model/template/repository reads, correct ID-to-count mapping, and no association query for an empty page; run `cd backend && ./mvnw -Dtest=ProjectManagementServiceTest test` and observe failure because the card path and batch repository method do not exist.
- [ ] 1.2 Add a controller RED contract test for `GET /api/v1/projects/summary` and a card-list response that excludes model/template/repository detail fields while preserving `workspaceCount`, `memberCount`, pagination metadata, and the stable API envelope; run `cd backend && ./mvnw -Dtest=ProjectControllerTest test` and observe failure.
- [ ] 1.3 Introduce a card response with only `id`, `name`, `description`, `scenario`, `type`, `workspaceCount`, `memberCount`, `updatedAt`, and `archived`, plus a summary response with `activeCount` and `archivedCount`; keep the existing full `ProjectResponse` for `GET /projects/{id}`.
- [ ] 1.4 Add repository methods that accept a collection of project IDs and return grouped workspace counts scoped by platform/project and the existing non-deleted workspace semantics; add one project aggregate count method for active/archived summary using the same visibility predicate as list.
- [ ] 1.5 Refactor the list service into bounded stages: load the visible page, return immediately for no rows, collect IDs, execute the grouped workspace query once, create a map, and map rows in memory; the list path must not invoke model repositories, template snapshot repositories, or repository configuration services.
- [ ] 1.6 Add `GET /api/v1/projects/summary` with the same authenticated platform/owner visibility rules as the list and exclude deleted projects; keep `GET /api/v1/projects/{id}` as the complete detail endpoint and leave its single-project reads lazy.
- [ ] 1.7 Re-run the focused backend tests and then `cd backend && ./mvnw test`; expected result: service interaction tests, controller contract tests, and the existing backend suite pass.
- [ ] 1.8 Update `apis/project-management.md` with complete sections for card list, summary, and detail: method/path, auth/cookies, query parameters, response envelope and fields, validation/auth errors, and curl examples; verify every endpoint mentioned in the doc matches a controller mapping.
- [ ] 1.9 Commit the backend unit, contract, implementation, and API-doc changes with `git add backend docs/api/project-management.md && git commit -m "perf: batch project card queries"`; record the focused test command and full-suite result in the task handoff.

## Task 2: Frontend project cards, summary, and independent states

**Files:**
- Modify: `frontend/src/modules/project/api.ts`
- Modify: `frontend/src/modules/project/stores/project.store.ts`
- Modify: `frontend/src/modules/project/components/ProjectCard.vue`
- Modify: `frontend/src/modules/project/pages/ProjectListPage.vue`
- Modify: `frontend/src/modules/project/api.spec.ts`
- Modify: `frontend/src/modules/project/stores/project.store.spec.ts`
- Modify: `frontend/src/modules/project/pages/ProjectListPage.spec.ts`
- Modify: `frontend/src/modules/project/components/ProjectDrawer.spec.ts` only if the new card/detail boundary changes its fixture contract

- [ ] 2.1 Add API RED tests for `listProjectsRequest` returning card fields and `getProjectSummaryRequest` unwrapping `{ activeCount, archivedCount }`; assert the list request sends page/size/like/archived and the summary request has no project ID; run `cd frontend && npm run test:unit -- src/modules/project/api.spec.ts` and observe failure.
- [ ] 2.2 Add store RED tests proving `loadProjects` stores server-provided `workspaceCount`, `loadProjectSummary` updates active/archived counts independently, summary failure preserves cards, and a stale list response cannot overwrite a newer query; run `cd frontend && npm run test:unit -- src/modules/project/stores/project.store.spec.ts` and observe failure.
- [ ] 2.3 Add page RED tests proving initial entry starts cards and summary independently, cards render before a slow summary, summary retry does not repeat the list request, and drawer requests remain absent until a project is opened; run `cd frontend && npm run test:unit -- src/modules/project/pages/ProjectListPage.spec.ts src/modules/project/components/ProjectDrawer.spec.ts` and observe failure.
- [ ] 2.4 Implement the typed summary API request and change the list mapping so it does not require model/template/repository fields; preserve the existing HTTP envelope unwrapping and mock transport behavior.
- [ ] 2.5 Implement separate store state and actions for project cards and summary, with a current-request token/query key for stale-response rejection; make filter/page changes reload only cards, while explicit refresh and project archive lifecycle refresh summary when required.
- [ ] 2.6 Update `ProjectListPage.vue` to start list and summary loads in parallel on entry, render local loading/error/retry states, and preserve existing URL filter restoration, page reset, pagination, and no-match behavior.
- [ ] 2.7 Update `ProjectCard.vue` to use `project.workspaceCount` as the initial display value and avoid deriving card counts from the global workspace store; preserve the existing drawer navigation and member-count display semantics.
- [ ] 2.8 Re-run the focused frontend tests and then `cd frontend && npm run typecheck && npm run build`; expected result: project API/store/page/card tests pass and production type/build checks are clean.
- [ ] 2.9 Commit the frontend changes with `git add frontend && git commit -m "feat: split project cards and summary loading"`; record focused tests, typecheck, and build output.

## Task 3: Platform layout boundary and cross-module verification

**Files:**
- Modify: `frontend/src/layouts/PlatformLayout.spec.ts` if required by observed mount behavior
- Modify: `frontend/src/modules/session-focus/components/SessionFocusDock.spec.ts` if required to assert one monitor lifecycle
- Modify: `frontend/src/router/index.ts` only if the entry lifecycle needs a minimal route-key fix revealed by tests
- Modify: `openspec/changes/project-query-batch-architecture/tasks.md` as tasks complete

- [ ] 3.1 Add or strengthen a layout/page integration RED test that mounts the authenticated platform layout, enters `/projects`, and asserts one session-monitor lifecycle plus one project-card request and one project-summary request; run the focused layout/session/project test command and observe failure only where the current behavior violates the new boundary.
- [ ] 3.2 Implement the minimal lifecycle fix, if needed, so `PlatformLayout` owns only the cross-page session monitor and does not duplicate project requests or mount a second monitor when the project page changes; do not alter session-monitor business semantics.
- [ ] 3.3 Run the combined frontend project/layout suite: `cd frontend && npm run test:unit -- src/layouts/PlatformLayout.spec.ts src/modules/session-focus/components/SessionFocusDock.spec.ts src/modules/project/api.spec.ts src/modules/project/stores/project.store.spec.ts src/modules/project/pages/ProjectListPage.spec.ts src/modules/project/components/ProjectDrawer.spec.ts`; expected result: all pass.
- [ ] 3.4 Run backend and frontend broader verification from the worktree: `cd backend && ./mvnw test`; `cd ../frontend && npm run typecheck && npm run build && npm run test:unit`; expected result: all pass with no N+1 interaction test regression.
- [ ] 3.5 Run `openspec validate project-query-batch-architecture --strict` and inspect `git diff --check`; expected result: OpenSpec and whitespace validation pass, and every proposal capability has a matching spec delta.
- [ ] 3.6 Commit the integration verification updates with `git add . && git commit -m "test: verify project entry query boundaries"` only if Task 3 changed files; otherwise record that no code change was needed.

## Workflow follow-up

- Before each task commit, perform the development-workflow task marker, code-review-spec checks, and domain-specific test gate required by the canonical workflow.
- After all task commits, run a plan audit against the specs, use the code-review skill for the full diff, run the task-closeout audit, archive the OpenSpec change, merge the task branch into `develop`, clean the worktree/branch, and run the final integration audit.
