# Audit Organization API Integration Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将审计记录、当前用户 Token 统计和组织管理页面全部接入真实 API，并完成 Runtime 上报、逻辑删除、错误恢复和文档验证闭环。

**Architecture:** 复用现有 Spring Boot 平台认证、统一响应和平台范围仓储；审计新增分页查询服务，Token 保持当前用户聚合并补齐 Runtime 配置验证，组织服务扩展部门/角色生命周期和逻辑删除。Vue 页面通过 API module + Pinia store 管理请求生命周期，Mock 仅用于测试。

**Tech Stack:** Java 21、Spring Boot、JPA、Flyway、H2/PostgreSQL/SQLite migrations、Vue 3、Pinia、TypeScript、Vitest、Playwright。

---

## 1. Establish backend contracts and audit query

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/audit/web/AuditLogQuery.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/audit/web/AuditLogResponse.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/audit/web/AuditLogQueryController.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/audit/service/AuditLogQueryService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/audit/repository/AuditLogRepository.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/audit/web/AuditLogQueryControllerTest.java`
- Modify: `apis/audit.md`

- [ ] 1.1 Write a failing controller/service test for platform-scoped paginated audit search, result filtering, detail lookup, invalid pagination, missing records, and safe actor/detail mapping; run `cd backend && ./mvnw -q -Dtest=AuditLogQueryControllerTest test` and confirm the new test fails because the route/service is absent.
- [ ] 1.2 Add the bounded repository queries, request/response records, service authorization and field mapping; preserve `code/message/data` success envelopes and stable error responses; rerun the focused backend test and verify it passes.
- [ ] 1.3 Update `apis/audit.md` with the Controller coverage table, request/query fields, auth, success/empty/error responses, and runnable curl examples; run `openspec validate --change audit-organization-api-integration` and verify the audit module docs cover every audit Controller.

## 2. Complete Token Runtime-to-statistics integration

**Files:**
- Modify: `.env.example`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/main/resources/application-dev.yml`
- Modify: `backend/src/main/resources/application-test.yml`
- Modify: `nexum-runtime/README.md`
- Modify: `nexum-runtime/plugins/token-usage/index.ts`
- Test: `backend/src/test/java/com/nexumcraft/platform/audit/service/TokenUsageIngestionServiceTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/auth/security/BearerSecurityIntegrationTest.java`
- Test: `nexum-runtime/test/token-usage-plugin.test.ts`

- [ ] 2.1 Add a failing integration/configuration test proving the Runtime plugin sends a valid `run.usage` event with bounded timeout and shared sink auth, and duplicate event delivery remains one record; run the focused backend/runtime tests and confirm the new assertion fails before implementation.
- [ ] 2.2 Wire the explicit sink URL/token/timeout configuration through dev/test templates and runtime plugin behavior without logging secrets; keep nullable provider token fields and current-user Asia/Shanghai aggregation semantics; rerun focused tests to green.
- [ ] 2.3 Add a real HTTP smoke path that posts one usage event, queries `/api/v1/audit/token-usage`, and verifies the project ranking and zero-data empty response; document the exact local setup in `nexum-runtime/README.md`.

## 3. Add organization logical deletion and complete backend management APIs

**Files:**
- Create: `backend/src/main/resources/db/migration-h2/V37__organization_logical_delete.sql`
- Create: `backend/src/main/resources/db/migration-postgresql/V37__organization_logical_delete.sql`
- Create/update dialect migration under `backend/src/main/resources/db/migration-h2/` and `backend/src/main/resources/db/migration-poc/` as required by the existing migration layout
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/domain/Department.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/domain/Role.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/repository/DepartmentRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/repository/RoleRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/service/OrganizationQueryService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/service/OrganizationCommandService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/web/OrganizationCommandController.java`
- Create/update request/response records under `backend/src/main/java/com/nexumcraft/platform/organization/web/`
- Test: `backend/src/test/java/com/nexumcraft/platform/organization/web/OrganizationQueryEndpointTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/organization/web/OrganizationCommandEndpointTest.java`

- [ ] 3.1 Write failing tests for department/role create-update-logical-delete, rejection of deleted/cross-platform parents and resources, built-in role protection, user status/role idempotency, and audit creation; run focused Spring tests and confirm failures are behavior failures rather than compilation typos.
- [ ] 3.2 Add additive deletion columns/defaults and entity/repository filters; keep UUID IDs and foreign-key history; run migration tests and verify active queries exclude deleted rows while historical relations remain readable.
- [ ] 3.3 Implement validated command DTOs, transactional services, permission checks, conflict errors, idempotent assignment, and REST path/query/body contracts; rerun focused endpoint tests including unauthorized, forbidden, validation, conflict and cross-platform cases.
- [ ] 3.4 Update `apis/organization.md` for every query and command endpoint, including logical deletion semantics, field tables, status codes and curl examples; verify Controller-to-module coverage.

## 4. Replace frontend seed data with real audit and Token API state

**Files:**
- Create: `frontend/src/modules/audit/api/audit-log.api.ts` or extend `frontend/src/modules/audit/api.ts`
- Modify: `frontend/src/modules/audit/stores/audit.store.ts`
- Modify: `frontend/src/modules/audit/pages/AuditLogPage.vue`
- Modify: `frontend/src/modules/audit/pages/TokenUsagePage.vue`
- Modify: `frontend/src/mock/handlers/audit.handlers.ts`
- Test: `frontend/src/modules/audit/api.spec.ts`
- Test: `frontend/src/modules/audit/stores/audit.store.spec.ts`
- Test: `frontend/src/modules/audit/pages/AuditLogPage.spec.ts`
- Test: `frontend/src/modules/audit/pages/TokenUsagePage.spec.ts`

- [ ] 4.1 Add failing Vitest coverage for audit API normalization, server-side keyword/result/page queries, loading/error/retry/empty states, and detail navigation; run `cd frontend && npm run test:unit -- src/modules/audit` and confirm the new expectations fail against the seed store.
- [ ] 4.2 Implement audit API/store/page loading lifecycle and detail loading, removing production seed usage while retaining Mock handlers for tests; make Token page use the real response contract, preserve stale-response guards and show explicit empty data; rerun focused unit tests to green.
- [ ] 4.3 Verify frontend compile and interaction quality with `npm run typecheck`, `npm run build`, and the relevant Playwright page flow against the local HTTP backend; confirm controls disable during requests and retries preserve context.

## 5. Wire organization pages and mutations

**Files:**
- Modify: `frontend/src/modules/organization/api.ts`
- Modify: `frontend/src/modules/organization/stores/organization.store.ts`
- Modify: `frontend/src/modules/organization/pages/UserManagePage.vue`
- Modify: `frontend/src/modules/organization/pages/DepartmentManagePage.vue`
- Modify: `frontend/src/modules/organization/pages/RoleManagePage.vue`
- Modify: `frontend/src/modules/organization/components/UserTable.vue`
- Modify: `frontend/src/modules/organization/components/DepartmentTree.vue`
- Modify: `frontend/src/modules/organization/components/RolePermissionPanel.vue`
- Modify: `frontend/src/mock/handlers/organization.handlers.ts`
- Modify: `frontend/src/mock/fixtures/organization.fixture.ts`
- Test: `frontend/src/modules/organization/api.spec.ts`
- Test: `frontend/src/modules/organization/stores/organization.store.spec.ts`
- Test: `frontend/src/modules/organization/pages/UserManagePage.spec.ts`
- Test: `frontend/src/modules/organization/pages/DepartmentManagePage.spec.ts`
- Test: `frontend/src/modules/organization/pages/RoleManagePage.spec.ts`

- [ ] 5.1 Add failing tests for create/disable/enable/assign-role, department create/update/logical-delete, role create/update/logical-delete, permission replacement, validation errors, forbidden recovery and refresh-after-success; run focused organization tests and confirm they fail before API methods/forms exist.
- [ ] 5.2 Implement API methods, typed request/response normalization, Pinia mutation lifecycle and modal/form components with pending, success, error, empty and permission-denied states; rerun focused tests to green.
- [ ] 5.3 Verify all organization pages use real HTTP in development, keep Mock transport isolated for tests, and ensure stale department/user responses cannot overwrite a newer selection; run `npm run typecheck`, focused unit tests and build.

## 6. Cross-cutting review and final verification

**Files:**
- Modify: `docs/superpowers/specs/2026-12-15-audit-organization-api-integration-design.md`
- Modify: `openspec/changes/audit-organization-api-integration/tasks.md`
- Review: all modified source, migration and API documentation files

- [ ] 6.1 Run backend full tests with `cd backend && ./mvnw -q test`, frontend full unit tests with `cd frontend && npm run test:unit`, frontend typecheck/build, Runtime tests with `cd nexum-runtime && npm test`, and `openspec validate --change audit-organization-api-integration`; record exit codes and fix all failures.
- [ ] 6.2 Perform plan/spec/code-review audit for REST path/query/body rules, platform authorization, idempotency, transaction boundaries, logging redaction, UI async lifecycle, and API documentation coverage; rerun affected tests after every fix.
- [ ] 6.3 Verify the real browser flow against `VITE_API_MODE=http`: login, open audit list/detail, view Token data after a Runtime event, create/update/logically delete organization resources, and confirm user-visible empty/error/retry states; only then mark all tasks complete and prepare the required Chinese Conventional Commit.

## Workflow follow-up

- Run the OpenSpec verification report and archive the change after implementation and review gates pass.
- Merge the task branch into the recorded `SOURCE_BRANCH=develop` only after the original checkout's unrelated changes are clean or explicitly integrated by the user.
