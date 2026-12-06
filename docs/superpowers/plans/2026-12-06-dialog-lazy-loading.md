# 全站业务弹框数据懒加载 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让所有业务详情 Dialog/Drawer 只在打开后读取专属数据，同时保留纯确认弹层和未实现功能的现有行为。

**Architecture:** 页面继续负责列表级数据；详情组件只传稳定资源 ID，由 Pinia store 调用已有详情/筛选接口并维护按 ID 的 loading、error 和 revision。项目、工作区新增前端详情 adapter 和 mock handler，Skill 版本历史沿用现有打开时加载，其他无独立读取的弹框通过负向测试确认不增加请求。

**Tech Stack:** Vue 3 `<script setup>`、Pinia、TypeScript、Vitest、Vite mock transport、Spring Boot 已有 REST API、OpenSpec。

---

### Task 1: Add scoped resource API adapters and store state

**Files:**
- Modify: `frontend/src/modules/project/api.ts`
- Modify: `frontend/src/modules/project/stores/project.store.ts`
- Modify: `frontend/src/modules/workspace/api.ts`
- Modify: `frontend/src/modules/workspace/stores/workspace.store.ts`
- Modify: `frontend/src/mock/handlers/core.handlers.ts`
- Test: `frontend/src/modules/project/api.spec.ts`
- Test: `frontend/src/modules/workspace/stores/workspace.store.spec.ts`

- [ ] Write failing tests for project detail, project-scoped workspace query, workspace detail, and stale target protection.
- [ ] Run the focused tests and confirm they fail because the scoped adapters/store actions do not exist.
- [ ] Implement `getProjectRequest`, `listWorkspacesRequest({ projectId })`, and `getWorkspaceRequest` using existing REST paths; add matching mock handlers that return fixture records by ID or project ID.
- [ ] Add store methods that keep scoped loading/error state and ignore responses for a newer resource revision; preserve existing full-list methods for list pages.
- [ ] Run the focused API/store tests and confirm they pass.

### Task 2: Make project and workspace overlays lazy

**Files:**
- Modify: `frontend/src/modules/project/pages/ProjectListPage.vue`
- Modify: `frontend/src/modules/project/components/ProjectDrawer.vue`
- Modify: `frontend/src/modules/workspace/components/WorkspaceDrawer.vue`
- Modify: `frontend/src/modules/workspace/components/WorkspaceSnapshotPanel.vue`
- Test: `frontend/src/modules/project/pages/ProjectListPage.spec.ts`
- Test: `frontend/src/modules/project/components/ProjectDrawer.spec.ts`
- Test: `frontend/src/modules/workspace/components/WorkspaceDrawer.spec.ts`

- [ ] Add failing component tests proving the project page does not request project workspaces before opening a drawer and the drawer requests only the selected project.
- [ ] Add failing component tests proving a workspace drawer requests the selected workspace by ID and keeps a retryable error state.
- [ ] Run the focused tests and confirm the failures are caused by the existing eager/cache-only behavior.
- [ ] Remove project-page eager workspace loading; load project detail on drawer mount, load project workspaces only for the active workspace tab, and render local loading/error/retry states.
- [ ] Load workspace detail when `WorkspaceDrawer` mounts or its ID changes, guard stale responses, and mount snapshot loading only after the current workspace is available.
- [ ] Run the focused component tests and confirm they pass without breaking archive/delete/create flows.

### Task 3: Audit remaining overlays and documentation

**Files:**
- Modify: `frontend/src/modules/marketplace/pages/SkillMarketplacePage.vue` only if audit reveals a regression
- Test: `frontend/src/modules/marketplace/skill-marketplace.spec.ts`
- Test: `frontend/src/modules/marketplace/pages/MarketplacePages.spec.ts`
- Test: `frontend/src/modules/audit/pages/AuditLogPage.spec.ts`
- Modify: `apis/project-management.md`
- Modify: `apis/workspace-management.md`
- Modify: `openspec/changes/dialog-lazy-loading/*`

- [ ] Add or update negative tests covering model edit, Skill upload/review, audit detail, and confirmation popovers: opening them must not issue an extra read; Skill version history must issue its read only on open.
- [ ] Run the overlay audit tests and confirm all existing lazy/non-reading behaviors pass.
- [ ] Document the scoped query and detail request timing without changing endpoint contracts.
- [ ] Validate the OpenSpec change strictly and ensure every task has a verification result.

### Task 4: Broader verification and closeout

- [ ] Run `npm run test:unit`, `npm run typecheck`, and `npm run build` in `frontend/`.
- [ ] Run applicable backend tests for project/workspace controllers and services.
- [ ] Review the diff against the design and frontend/backend reliability checklists; fix findings and re-run verification.
- [ ] Complete the per-task audit, commit the implementation, merge to `develop`, verify ancestry and clean worktree, then archive OpenSpec.
