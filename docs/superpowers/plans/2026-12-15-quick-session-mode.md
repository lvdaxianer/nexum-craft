# 快速会话模式 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在不改变项目模式的前提下，新增拥有临时工作区、标签、归档、恢复和完整 Fork 能力的独立会话模式。

**Architecture:** Spring 平台新增一等会话元数据和标签资源，临时工作区使用 `SESSION` 来源；Nexum Runtime 继续持有消息历史并通过服务端 Gateway 提供聊天与 Fork；Vue 前端新增独立三列会话页面和 Pinia store。

**Tech Stack:** Spring Boot/JPA/Flyway/H2/PostgreSQL、Nexum Runtime、Vue 3 + TypeScript + Pinia + Element Plus、Vitest、Maven。

---

### Task 1: 会话资源与数据库基础

**Files:**

- Create: `backend/src/main/resources/db/migration/V33__quick_session_mode.sql`
- Create: `backend/src/main/resources/db/migration-postgresql/V33__quick_session_mode.sql`
- Create: `backend/src/main/resources/db/migration-h2/V33__quick_session_mode.sql`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/domain/ConversationSession.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/domain/ConversationSessionStatus.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/domain/ConversationSessionTitleSource.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/domain/ConversationTag.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/domain/WorkspaceOrigin.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/domain/WorkspaceConfiguration.java`
- Modify: workspace repositories and project/workspace list queries to exclude `SESSION` origin by default
- Create: `backend/src/test/java/com/nexumcraft/platform/session/repository/ConversationSessionSchemaTest.java`
- Create: `backend/src/test/java/com/nexumcraft/platform/session/domain/ConversationSessionTest.java`

- [ ] Write failing schema tests for session tables, tag uniqueness, workspace origin and project query exclusion.
- [ ] Run `mvn -q -Dtest=ConversationSessionSchemaTest,ConversationSessionTest test` and confirm failure before migration/domain implementation.
- [ ] Add the Flyway migrations and domain enums/entities with UUID-safe constraints, version columns and Chinese Javadocs.
- [ ] Update repository query boundaries without changing existing project-mode API behavior.
- [ ] Run focused tests, then `mvn -q -Dtest=ConversationSessionSchemaTest,ConversationSessionTest,WorkspaceRepositoryTest test`.
- [ ] Perform task audit and commit with `Refs: OpenSpec quick-session-mode task 1.1`.

### Task 2: 会话服务与平台 API

**Files:**

- Create: `backend/src/main/java/com/nexumcraft/platform/session/repository/ConversationSessionRepository.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/repository/ConversationTagRepository.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/service/ConversationSessionService.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/service/ConversationTagService.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/web/ConversationSessionController.java`
- Create: request/response records under `backend/src/main/java/com/nexumcraft/platform/session/web/`
- Create: `backend/src/test/java/com/nexumcraft/platform/session/service/ConversationSessionServiceTest.java`
- Create: `backend/src/test/java/com/nexumcraft/platform/session/web/ConversationSessionControllerTest.java`
- Create: `apis/session-management.md`

- [ ] Write failing service/controller tests for create idempotency, pagination, ownership, rename, tag lifecycle, archive/restore and compensation.
- [ ] Implement repositories and service methods with explicit `Pageable`, stable errors, optimistic versioning and reverse-order cleanup.
- [ ] Implement REST controllers with path IDs, query pagination/filter metadata and body-only resource inputs.
- [ ] Add API documentation covering authentication, request/response examples, errors and pagination.
- [ ] Run focused service/controller tests and the REST API documentation gate.
- [ ] Audit, mark task 1.2 complete, and commit with `Refs: OpenSpec quick-session-mode task 1.2`.

### Task 3: Runtime Gateway、Fork 与同源代理

**Files:**

- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/NexumSessionRequest.java`
- Modify/Create: `backend/src/main/java/com/nexumcraft/platform/session/service/HttpNexumSessionGateway.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/service/ConversationSessionNexumBridgeService.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/web/ConversationSessionNexumBridgeController.java`
- Modify: `nexum-runtime/src/runtime-factory.ts` only if the existing server route needs explicit exposure
- Create/Modify: focused gateway and runtime tests

- [ ] Add failing tests for no-project session prompt context, Runtime Fork message-history preservation, archived write rejection and SSE checkpointing.
- [ ] Implement the gateway and proxy with server-side Runtime token, bounded timeout, safe error translation and required logging boundaries.
- [ ] Wire Fork compensation so platform metadata is saved only after Runtime/workspace preparation succeeds.
- [ ] Run gateway, bridge and runtime focused tests, then inspect request paths for authorization leaks.
- [ ] Audit and commit with `Refs: OpenSpec quick-session-mode tasks 2.1-2.2`.

### Task 4: Vue 会话模式三列页面

**Files:**

- Create: `frontend/src/modules/session-mode/api.ts`
- Create: `frontend/src/modules/session-mode/session.types.ts`
- Create: `frontend/src/modules/session-mode/stores/session-mode.store.ts`
- Create: `frontend/src/modules/session-mode/pages/SessionModePage.vue`
- Create: `frontend/src/modules/session-mode/components/SessionTagRail.vue`
- Create: `frontend/src/modules/session-mode/components/SessionListPane.vue`
- Create: `frontend/src/modules/session-mode/components/SessionChatPane.vue`
- Modify: `frontend/src/components/navigation/AppSidebar.vue`
- Modify: `frontend/src/router/index.ts`
- Create: focused Vitest specs for API/store/page/components

- [ ] Write failing tests for route query restoration, tag filter, create, rename, Fork, archive/restore and repeated-click protection.
- [ ] Implement typed API/store with request sequencing, explicit pagination and stable-ID merges.
- [ ] Implement the three-column layout using existing Element Plus primitives and the existing ChatSurface adapter boundary.
- [ ] Add title generation handling, local pending/error/empty states, keyboard/URL behavior and responsive panel switching.
- [ ] Run focused unit tests, `npm run typecheck`, and the frontend interaction audit checklist.
- [ ] Audit and commit with `Refs: OpenSpec quick-session-mode tasks 3.1-3.3`.

### Task 5: 集成验证与收尾

**Files:**

- Modify: `openspec/changes/quick-session-mode/tasks.md`
- Modify: related specs if implementation reveals contract deltas
- Modify: `docs/product/01-scenarios-and-interaction.md` if product documentation is required

- [ ] Run `openspec validate quick-session-mode --strict` and `openspec verify quick-session-mode`.
- [ ] Run `mvn -q test`, `npm run typecheck`, `npm run test:unit`, and `npm run build` from the task worktree/integration branch.
- [ ] Perform plan-implementation consistency audit, code-review-spec review, frontend interaction review, backend reliability review, secret/artifact check and final task-closeout audit.
- [ ] Mark all OpenSpec tasks complete, archive the change, merge the task branch into `develop`, and verify ancestry and a clean task worktree before cleanup.
