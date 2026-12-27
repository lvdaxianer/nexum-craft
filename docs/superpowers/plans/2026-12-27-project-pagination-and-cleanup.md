# Project Pagination and Cleanup Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将项目列表改为默认每页 10 条的服务端分页查询，并通过现有接口安全清理名称以 `Todo 浏览器压测` 开头的项目。

**Architecture:** 后端在现有项目查询边界上增加分页、名称关键字和归档状态参数，使用统一 `PageResponse` 返回元数据；前端 store 保存当前页和筛选状态，并用请求序列忽略过期响应。清理操作不增加批量删除接口，先列出精确匹配项目，再按归档保护逐个调用现有归档/逻辑删除接口。

**Tech Stack:** Spring Boot 3.5 / Spring Data JPA / JUnit 5 / Vue 3 / Pinia / TypeScript / Vitest / Element Plus / OpenSpec。

---

## Files and responsibilities

- Modify `backend/src/main/java/com/nexumcraft/platform/project/repository/ProjectRepository.java`: add platform/owner-scoped `Page<ProjectConfiguration>` queries with optional archive and name filters.
- Modify `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectManagementService.java`: normalize bounded page input, fetch page, and map to `PageResponse<ProjectResponse>` while preserving authorization.
- Modify `backend/src/main/java/com/nexumcraft/platform/project/web/ProjectController.java`: expose validated `page`, `size`, `like`, and `archived` query parameters.
- Modify `backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java`: prove request/response contract, isolation, filtering, and invalid bounds.
- Modify `frontend/src/modules/project/api.ts`: request page parameters and normalize backend page metadata.
- Modify `frontend/src/modules/project/stores/project.store.ts`: store page state, request sequence, and page-aware structural updates.
- Modify `frontend/src/modules/project/pages/ProjectListPage.vue`: render page state, reset page on filter changes, and keep existing cards mounted during refresh.
- Modify `frontend/src/modules/project/pages/ProjectListPage.spec.ts` and `frontend/src/modules/project/api.spec.ts`: cover page behavior, request parameters, stale responses, and refresh stability.
- Modify `apis/project-management.md`: document `GET /api/v1/projects` query parameters, response fields, errors, and curl example.
- Modify `openspec/changes/project-pagination-and-cleanup/tasks.md`: mark task 1.1 only after all gates pass.

## Task 1: Implement the paginated project list and verify the cleanup

### Step 1: Write the failing backend contract test

Add a `ProjectControllerTest` case that creates more than 10 visible projects and requests `/api/v1/projects?page=1&size=10&like=压测&archived=false`. Assert the current implementation does not yet expose `data.items` and pagination metadata, establishing the RED failure.

Run:

```bash
cd backend
mvn -q -Dtest=ProjectControllerTest#shouldReturnPagedProjectsWithFilters test
```

Expected: FAIL because the current endpoint returns a raw project array.

### Step 2: Write the failing frontend API/store/page tests

Add tests that assert `listProjectsRequest({ page: 2, pageSize: 10, like: '压测', archived: false })` sends the query, the store defaults to page size 10, changing the tab/search resets to page 1, and an older delayed response cannot replace a newer page. Add a page test that delays refresh and asserts the existing card DOM node remains mounted.

Run:

```bash
cd frontend
npm run test:unit -- --run src/modules/project/api.spec.ts src/modules/project/pages/ProjectListPage.spec.ts
```

Expected: FAIL because the project API returns an array and the page has no server pagination state.

### Step 3: Implement the backend minimally

Use Spring Data `Page` and `PageRequest` with stable `id desc` sorting. Normalize page to at least 1 and size to 1–100 with default 10, and reject invalid values using the existing stable validation contract. Add two repository query methods for platform-admin and owner-scoped access; both must include `deleted=false`, optional `archived`, and case-insensitive name contains matching. Return `PageResponse.of(mappedItems, safePage, safeSize, total)` from the service.

Run the focused backend test again and expect PASS. Then update `apis/project-management.md` with the complete `GET /api/v1/projects` contract: all query parameters, headers/cookies, success page response, invalid input/unauthorized errors, and a runnable curl example.

### Step 4: Implement the frontend minimally

Define a typed `ProjectPage` response and map backend `page`, `pageSize`, `total`, and `totalPages` into it. Keep separate current filter state (`active`/`archived`, keyword, page) in the store, use a monotonically increasing request sequence, and preserve old items while a refresh is pending. The page must reset to page 1 on tab/search changes, render Element Plus pagination only when useful, and retain existing empty/error/retry behavior. Use stable project IDs for cards and update/archive/restore/delete locally; re-fetch only when the changed project leaves the current page membership.

Run the focused frontend tests and expect PASS.

### Step 5: Run broader verification and audits

Run:

```bash
cd backend && mvn -q -Dtest=ProjectControllerTest test
cd ../frontend && npm run test:unit -- --run src/modules/project
npm run typecheck
cd .. && openspec validate project-pagination-and-cleanup --strict
```

Review the full diff against `proposal.md`, `design.md`, `specs/platform/project-list-filtering/spec.md`, the backend checklist, the frontend interaction checklist, and `code-review-spec`. Fix all applicable findings and repeat focused/broader checks.

### Step 6: Execute and verify the requested cleanup through APIs

Using the authenticated local platform session, fetch all project pages with `like=Todo%20%E6%B5%8F%E8%A7%88%E5%99%A8%E5%8E%8B%E6%B5%8B`, record each matching ID/name/archive state, call `POST /api/v1/projects/{id}/archive` for active projects, then call `DELETE /api/v1/projects/{id}` for every now-archived project. Do not issue direct SQL deletes. Re-fetch all pages and query the project table read-only to verify every matching record has `deleted=true`, and record any failure instead of claiming full cleanup.

### Step 7: Mark complete and commit

Only after RED/GREEN, API documentation, broader verification, plan audit, code review, per-task audit, and cleanup evidence pass:

```bash
git add backend frontend apis/project-management.md openspec/changes/project-pagination-and-cleanup docs/superpowers/specs/2026-12-27-project-pagination-and-cleanup-design.md docs/superpowers/plans/2026-12-27-project-pagination-and-cleanup.md
git commit -m "$(cat <<'EOF'
✨ feat(project): 添加项目分页与压测项目清理

项目列表改为服务端分页，默认每页 10 条，并保留名称搜索、归档筛选和权限隔离。压测项目通过现有归档与逻辑删除接口清理，避免绕过审计和状态保护。

Refs: OpenSpec project-pagination-and-cleanup task 1.1
EOF
)"
```
