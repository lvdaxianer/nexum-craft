# Global Query Boundaries Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将全仓库列表读取改造成可拆分、可批量组装、可惰性加载且由数据库负责分页的查询边界，避免 N+1、无界内存分页和详情提前加载。

**Architecture:** 每个资源按 `card/list`、`summary`、`options`、`detail/history` 分层；同屏必需的关联字段在当前页 ID 集合上批量读取并以内存 Map 组装，详情正文和文件内容只由显式操作读取。后端 service 负责边界与批量查询，controller/DTO 保持统一 envelope，前端 API/store/组件分别维护局部 loading、error、retry 和过期响应保护。

**Tech Stack:** Spring Boot 3.5 / Java 21 / Spring Data JPA / Maven；Vue 3 / TypeScript / Pinia / Vitest / Vite；OpenSpec；REST API 文档。

---

## Files and responsibilities

- Query-boundary inventory and tests: `backend/src/test/java/com/nexumcraft/platform/query/QueryBoundaryInventoryTest.java` plus module service/controller tests.
- Workspace reads: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceManagementService.java`, workspace repositories/controller/DTO; frontend workspace API/store/list/card/drawer.
- Session reads: `backend/src/main/java/com/nexumcraft/platform/session/service/ConversationSessionService.java`, session tag repositories/controller/DTO; frontend session API/store/list/workbench.
- Prompt/scenario reads: prompt/scenario services, repositories, controllers and DTOs; marketplace/scenario APIs, stores, cards and drawers.
- Dashboard reads: `DashboardQueryService.java`, `DashboardController.java`, repositories; dashboard API/store/page.
- Project options: project controller/query service/repository; project store/API and `TokenUsagePage.vue`.
- Material/version reads: material service/repository/controller; `WorkspaceVersionManifestStore.java`, `WorkspaceDiffService.java`, blob/version repositories; material/version/diff APIs and drawers.
- Contracts and durable requirements: `openspec/changes/global-query-boundaries/*`, `docs/superpowers/specs/2026-12-28-global-query-boundaries-design.md`, this plan, and `docs/product/02-domain-model-and-api.md`.

## Task 1: Establish the repository-wide baseline

- [ ] Add `QueryBoundaryInventoryTest.java` with a checked-in list of target list methods and an assertion that list mapper bodies do not invoke repositories, object storage or gateways. Record known exceptions only where the method is a detail operation.
- [ ] Add focused service tests for empty pages, one-row pages and multi-row pages. Use Mockito invocation counts to assert that association reads are zero for empty pages and fixed-batch for non-empty pages.
- [ ] Run the focused RED command first:

  ```bash
  cd backend
  mvn -q -Dtest='*QueryBoundary*' test
  ```

  Expected result: the new baseline tests fail because the audited list implementations still contain per-item reads or have no inventory coverage.

- [ ] Implement only the test fixtures and inventory helper needed to make the baseline executable; do not change production behavior in this task.
- [ ] Run the GREEN command and OpenSpec validation:

  ```bash
  cd backend && mvn -q -Dtest='*QueryBoundary*' test
  cd .. && openspec validate global-query-boundaries --strict
  ```

  Expected result: baseline tests pass and OpenSpec reports the change valid.

## Task 2: Refactor workspace card reads

- [ ] Introduce/adjust a `WorkspaceCardResponse` containing only ID, name, project summary, type, branch, status, tags, updated time and page metadata. Keep path, task detail, snapshots and file data in the existing detail response.
- [ ] Add repository methods accepting current-page ID collections for project and task associations. In `WorkspaceManagementService`, return immediately for an empty page; otherwise load each association once, build maps keyed by workspace/project ID, and make the card mapper pure.
- [ ] Add RED tests to `WorkspaceManagementServiceTest.java` and `WorkspaceControllerTest.java` for empty-page no-association reads, one-vs-many fixed invocations, platform scoping and detail-only fields absent from cards. Run:

  ```bash
  cd backend && mvn -q -Dtest='WorkspaceManagementServiceTest,WorkspaceControllerTest' test
  ```

- [ ] Update workspace API types/store/page/card/drawer and mock handlers so `loadWorkspaces()` only fills cards and `loadWorkspaceDetail(id)` runs when the drawer opens. Keep separate loading/error/retry state and ignore stale detail responses after target changes.
- [ ] Run:

  ```bash
  cd frontend && npx vitest run src/modules/workspace && npm run typecheck
  ```

  Expected result: list tests prove no detail request on mount; drawer tests prove open-triggered detail and retry.

## Task 3: Refactor session/tag reads

- [ ] Add batch methods to `ConversationSessionTagRepository` and `ConversationTagRepository` for all session IDs on the current page. Change `ConversationSessionService.list` to build tag maps once and keep `toResponse` free of repository calls.
- [ ] Add RED/GREEN coverage in the session service/controller/contract tests for empty pages, 1 vs many sessions, owner/platform scope and no runtime body in cards. Run:

  ```bash
  cd backend && mvn -q -Dtest='ConversationSessionServiceTest,ConversationSessionControllerTest,ConversationSessionControllerContractTest' test
  ```

- [ ] Update session API/store/list/workbench so runtime and message reads are triggered only after selecting a session. Add request generation/resource-ID guards so stale session A responses cannot overwrite session B.
- [ ] Run:

  ```bash
  cd frontend && npx vitest run src/modules/session && npm run typecheck
  ```

## Task 4: Split prompt/scenario card and detail reads

- [ ] Change prompt list mapping to use a card DTO and a batch/current-version query. Move full `content` to an explicit detail/edit read. Test that list mapping has no version repository call per prompt.
- [ ] Change scenario template list mapping to batch template-skill, prompt, version and availability metadata for the current page. Keep form options, detail and version history independent; remove per-card repository and object-store calls.
- [ ] Add backend tests for prompt/scenario empty pages, fixed query counts, scope, card field exclusion and detail-only content. Run prompt and scenario service/controller test classes.
- [ ] Update `prompt-api.ts`, prompt store/card/edit drawer, scenario API/store/card/form/history drawer and mock handlers. Verify editor/history loads happen on open and each failure is locally retryable:

  ```bash
  cd frontend && npx vitest run src/modules/marketplace src/modules/scenario-template && npm run typecheck
  ```

## Task 5: Make Dashboard sections independently paged

- [ ] Replace `DashboardQueryService.projects()` and `.activities()` full reads plus `slice` with repository-level `Pageable` queries, deterministic sort and scoped filters. Keep stats as bounded aggregate reads.
- [ ] Add RED/GREEN tests for large result sets, page boundaries, empty platforms and bounded invocations:

  ```bash
  cd backend && mvn -q -Dtest='DashboardQueryServiceTest,DashboardControllerTest' test
  ```

- [ ] Preserve independent dashboard API/store/page states for stats, projects and activities. Add tests for one-section failure, single-section refresh and stale response protection:

  ```bash
  cd frontend && npx vitest run src/modules/dashboard && npm run typecheck && npm run build
  ```

## Task 6: Add lightweight project options

- [ ] Add an options response and route in the project query controller/service/repository with only ID, name and active/archive state. Use the same platform visibility boundary as project cards.
- [ ] Add backend and frontend API/store contract tests proving options exclude project details and empty visibility returns a successful empty list.
- [ ] Change `TokenUsagePage.vue` and token usage store to request options only when the selector is opened or an explicit filter operation needs them. Add retryable selector error state and keep stats/ranking usable when options fail:

  ```bash
  cd frontend && npx vitest run src/modules/audit/pages/TokenUsagePage.spec.ts src/modules/audit/stores/token-usage.store.spec.ts && npm run typecheck
  ```

- [ ] Review organization, model, skill, audit and marketplace lists. Record modules with no evidence of a list-loop read, and do not refactor them merely for symmetry.

## Task 7: Bound materials, manifests and diffs

- [ ] Replace `ProjectMaterialService.searchForAi` unbounded read/memory slice with database pagination or a documented bounded query. Add tests for large result sets, empty matches and permission scope.
- [ ] Make manifest page loading batch blob metadata by current-page hashes and skip the batch on empty pages. Keep file content behind the single-file diff/detail endpoint; return binary/truncated markers without loading unselected content.
- [ ] Update material and workspace version/diff APIs, stores, library/detail/diff components and mocks. Add tests proving list pages contain summaries only and detail content is loaded on explicit open:

  ```bash
  cd backend && mvn -q -Dtest='ProjectMaterialServiceTest,ProjectMaterialControllerTest,WorkspaceDiffServiceTest,*WorkspaceVersion*Test' test
  cd ../frontend && npx vitest run src/modules/project-material src/modules/workspace && npm run typecheck
  ```

## Task 8: Cross-module regression and API documentation

- [ ] Run backend full suite, frontend unit suite, typecheck and build. Fix regressions at the owning task boundary rather than weakening tests:

  ```bash
  cd backend && mvn -q test
  cd ../frontend && npm run test:unit && npm run typecheck && npm run build
  ```

- [ ] Update `docs/product/02-domain-model-and-api.md` (or the module-specific API document if the documentation gate identifies one) for every changed route: card fields, pagination, options, detail, error envelope and lazy-load trigger.
- [ ] Run OpenSpec and API documentation checks, then scan list mappers for repository/remote calls:

  ```bash
  cd ..
  openspec validate global-query-boundaries --strict
  rg -n "(repository|Repository|blob|storage|gateway)\.(find|exists|load|read|head)|findBy.*\(.*\.getId\(\)" backend/src/main/java/com/nexumcraft/platform
  ```

## Task 9: Per-task audit, integration and archive

- [ ] For each task, run plan-implementation consistency audit, code-review-spec, backend/frontend applicable domain gates, project-hygiene secret/artifact check and task-specific tests before marking its OpenSpec checkbox complete.
- [ ] Commit each verified task on its own `features/✅CHG-032-Tn--...` worktree, merge with `--no-ff` into `develop`, verify ancestry, remove the clean task worktree and delete only the merged task branch.
- [ ] After all tasks are merged, run the full verification commands again, confirm `develop` is clean, and archive the OpenSpec change. Verify archived specs preserve the five new capabilities and modified project capability.

## Self-review

- Spec coverage: project cards/summary/detail/options are covered by the modified project delta; workspace, session, prompt/scenario, Dashboard and version/material boundaries each have a dedicated capability and task group.
- Placeholder scan: no unfinished placeholder or unspecified implementation step is used in this plan; every task names concrete files and verification commands.
- Type consistency: card/detail/options terminology is used consistently across backend DTOs, frontend APIs and specs; list pages never depend on detail-only content.
