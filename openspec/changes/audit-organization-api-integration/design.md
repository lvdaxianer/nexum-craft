# Design

## Context

See `proposal.md` for the user-facing problem and scope. The current backend already persists `AuditLog` and `TokenUsageEvent`, and already exposes partial Token and organization read/write APIs. The frontend uses real HTTP transport in development, but the audit list still reads a local seed store, organization pages only cover a subset of reads, and department/role lifecycle operations are absent. Existing platform entities use UUID identifiers, `ApiResponse`/`ApiErrorResponse` envelopes, Bearer authentication, Flyway migrations, and platform-scoped repositories.

## Goals / Non-Goals

**Goals:**

- Make audit records queryable through a bounded, platform-scoped REST API and consume them from the audit page.
- Preserve the existing current-user Token usage contract while making Runtime hook configuration and real HTTP data observable end to end.
- Complete organization lifecycle APIs and page interactions for users, departments, roles, and role permissions, including logical deletion.
- Keep tenant isolation, authorization, stable errors, auditability, idempotency, and loading/error/empty/retry UI states testable.
- Update API documentation and OpenSpec deltas so every changed external Controller is covered.

**Non-Goals:**

- Adding platform-wide Token analytics or cross-user ranking; the accepted scope remains current-user statistics.
- Building a permission-definition editor; permissions remain a platform-managed catalog and only role-to-permission assignment is editable.
- Physically deleting organization rows or rewriting historical audit/Token data.
- Introducing a new persistence technology, cache, queue, or external analytics service.

## Decisions

### 1. Use vertical slices with one shared contract

Implement audit query, Token runtime integration, and organization management as independently testable slices. Each slice updates backend contract, frontend API/store/page behavior, Mock handlers, tests, and module documentation together. This is preferred over a frontend-first approach because current failures are contract and persistence related, and preferred over a single large backend-first batch because each slice can be verified before the next one.

### 2. Add a dedicated audit query service and bounded repository methods

Expose `GET /api/v1/audit/logs` for paginated search/filter and `GET /api/v1/audit/logs/{id}` for detail. Query parameters carry `keyword`, `result`, `page`, and `pageSize`; the repository applies `platformId` in every query and returns a bounded `Page`. Actor display names are batch-loaded for the page to avoid per-row database calls. The existing audit writers remain the source of records; their details stay redacted and are parsed only as safe display text.

### 3. Keep Token aggregation current-user scoped and make Runtime configuration explicit

Keep `TokenUsageQueryService` scoped to `AuthenticatedUser.id()` and `platformId`. The Runtime plugin continues posting `run.usage` to the internal sink with the configured shared token, bounded timeout, and idempotency key already represented by eventID/runID. Add dev/test configuration and integration coverage that proves a real event reaches the sink and appears in the query response. No frontend seed data is used in HTTP mode; empty database results remain a true empty state.

### 4. Model organization deletion as logical state, not physical removal

Add a non-null `deleted` flag and deletion timestamp/actor fields to departments and roles using a backward-compatible Flyway migration for PostgreSQL and H2/SQLite variants used by the project. Default reads and new writes filter `deleted=false`; deletion records an audit event and preserves foreign-key history. Built-in roles cannot be deleted. A department with users or descendants can be marked deleted only after an explicit reassignment/retirement policy is satisfied by the command service; the API returns a conflict rather than silently moving users.

### 5. Make page operations call one store lifecycle

Extend the organization API module with create/update/delete/status/assignment functions, and keep request state in the Pinia store. Every mutation sets a busy state, prevents duplicate activation, applies local state only after confirmed success, refreshes the affected page/tree, and exposes a retryable error with the original form context. Audit and Token pages use sequence guards so stale filter responses cannot overwrite newer state.

### 6. Preserve the existing response and auth boundaries

All JSON success responses use `code/message/data`; all errors use the established error contract with `errorCode`, Chinese `message`, `traceId`, and safe `details`. Organization writes require the existing permission authority, audit reads use the existing audit-read authority, and internal Token ingestion uses only the Runtime sink credential. No new frontend auth storage or browser-facing internal endpoint is introduced.

### 7. Enforce real HTTP outside unit tests

`apiMode` resolves to `http` for every normal browser/development/production runtime and to `mock` only when Vite runs with the explicit `test` mode. `VITE_API_MODE=mock` is no longer a normal browser escape hatch. Session and Delivery pages also ignore their former Mock overrides and use their real adapters whenever they are rendered. This prevents a page from appearing populated by local fixtures while the rest of the application is connected to the backend.

## Risks / Trade-offs

- [Risk] Existing databases may have rows without new deletion columns → Mitigation: add defaults and backfill active rows in an idempotent migration; verify both Flyway and JPA validation.
- [Risk] Logical deletion can leave users pointing at deleted departments → Mitigation: reject deletion with active members/children until the caller explicitly reassigns them; keep historical foreign keys intact.
- [Risk] Runtime usage events may be absent or have incomplete provider token fields → Mitigation: distinguish empty data from transport failure and preserve nullable token fields without estimates.
- [Risk] Audit details from older writers may contain inconsistent JSON → Mitigation: return bounded safe text/structured fields and never expose raw exception or credential values.
- [Risk] Concurrent organization mutations can produce duplicate relationships or stale UI → Mitigation: database uniqueness constraints, transactional service methods, idempotent assignment, and post-success refresh.
- [Risk] The current checkout has unrelated uncommitted UI changes → Mitigation: all implementation remains in the dedicated worktree; integration/merge is gated on the source checkout becoming clean.

## Migration Plan

1. Add additive organization deletion columns and indexes with active defaults.
2. Deploy backend query/write endpoints and keep existing read endpoints backward compatible.
3. Configure Runtime sink URL/token/timeout in the same environment as the backend; verify a sample `run.usage` event and idempotent retry.
4. Deploy frontend API/store/page changes; every normal browser runtime uses HTTP, while explicit test mode imports Mock transport only for isolated automated tests.
5. If rollback is needed, revert frontend route usage and disable new write controls; additive columns and persisted audit/Token rows remain compatible with the previous code.

## Open Questions

None. The accepted scope fixes current-user Token statistics, all existing key audit operations, full organization writes, and logical deletion.
