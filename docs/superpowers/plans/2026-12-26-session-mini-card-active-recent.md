# Session Mini Card Active + Recent Groups Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the session mini card show up to 5 in-progress sessions and up to 5 recently opened sessions (total ≤10, deduplicated across groups, scrollable inside the card), backed by explicit `recentKeys`/`recentItems` support on `/session-monitors`.

**Architecture:** Frontend tracks real user session opens per user in `localStorage` and sends the top 5 keys as comma-joined `recentKeys` on the existing 5s monitor poll. Backend resolves those keys via ownership-scoped SQL `IN` queries, merges them with base candidates by stable key for a single deduplicated batch Runtime `/state` aggregation, and returns `recentItems` ordered by `recentKeys`. Frontend selects groups via a pure function and renders two labelled sections in one scrollable list.

**Tech Stack:** Java 21 / Spring Boot 3 / Spring Data JPA (H2 tests) / Maven; Vue 3 + Pinia + TypeScript + Vitest + Playwright; OpenSpec CLI.

---

### Task 1: Backend `recentKeys` and `recentItems` support (OpenSpec `1.1`)

**Boundary and dispatch:**
- Branch / worktree: `features/✅CHG-028-T1--监控接口支持最近目标`, `.claude/worktrees/features/✅CHG-028-T1--监控接口支持最近目标`, `SOURCE_BRANCH=develop` in `.source_branch`.
- Module-oriented owner: session monitor query boundary (`session.monitor` + `SessionMonitorController` + DTOs).
- Owned responsibility: bounded `recentKeys` parsing/validation, ownership-scoped candidate lookup by IDs, deduplicated single aggregation, `recentItems` mapping in requested key order, cache key isolation, REST doc update.
- Allowed files:
  - Modify:
    - `backend/src/main/java/com/nexumcraft/platform/session/web/SessionMonitorController.java`
    - `backend/src/main/java/com/nexumcraft/platform/session/web/SessionMonitorPageResponse.java`
    - `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorQuerySpec.java`
    - `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorConstants.java`
    - `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorCandidateLoader.java`
    - `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorService.java`
    - `backend/src/main/java/com/nexumcraft/platform/session/repository/SessionBindingRepository.java`
    - `backend/src/main/java/com/nexumcraft/platform/session/repository/ConversationSessionRepository.java`
    - `apis/session-management.md`
  - Create:
    - `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorRecentKeyCodec.java` (package-private or public final helper, ≤350 lines, high comment ratio)
    - `backend/src/test/java/com/nexumcraft/platform/session/monitor/SessionMonitorRecentKeyCodecTest.java` (if logic separated for clean testing)
  - Modify tests (add focused cases without weakening existing assertions):
    - `SessionMonitorServiceTest.java`, `SessionMonitorCandidateLoaderTest.java`, `SessionMonitorRepositoryTest.java`, `SessionMonitorControllerContractTest.java` (update Mockito stubs only if strictly necessary; prefer 3-arg overloads so old tests pass unchanged)
  - Update: `openspec/changes/session-mini-card-active-recent-groups/tasks.md` (only `1.1` after all gates pass)
- Out of scope: `frontend/` files, DB schema migrations, permission registry changes, new env vars.
- Dispatch decision: main agent executes directly inside the T1 worktree (all Bash calls with explicit `cwd`, Edit/Write with absolute paths). Subagent default cwd is the main checkout; prior task learned that misrouted commands write outside the worktree. Single shared aggregation contract makes sequential atomic work preferable.

**Steps:**
1. Write RED tests first:
   - `SessionMonitorRecentKeyCodec` (or service-level equivalent): extracts `workspace:` and `quick:` UUID IDs, ignores malformed/foreign keys safely, dedupes preserving first-seen order, normalizes to at most 10.
   - `SessionMonitorServiceTest`: `list(actor, 0, 10, recentKeys)` returns `recentItems` in requested order; overlap candidate triggers only one `gateway.fetchState(runtimeSessionId)` call; over-limit (>10) raw `recentKeys` throws `ProjectException` and gateway never called; different `recentKeys` sets do not share cached pages (verify two calls with same page/size but different recent keys return respective recent items); non-accessible candidate missing from loader output is absent from `recentItems`.
   - `SessionMonitorCandidateLoaderTest`: `loadRecent` calls repo with `PageRequest.of(0, 10)` and skips repo call when ID list empty.
   - `SessionMonitorRepositoryTest` (H2): new `findMonitorCandidatesByWorkspaceIds` / `findMonitorCandidatesBySessionIds` exclude other-owner and archived rows while returning matching owned rows.
   - `SessionMonitorControllerContractTest`: `recentKeys` comma-separated binding calls 4-arg service and serializes non-null `recentItems` array; default call serializes `recentItems: []`; >10 `recentKeys` returns `400` and never calls service (Mockito `never()`).
2. Run RED:
   - `mvn -f backend/pom.xml -Dtest='SessionMonitorRecentKeyCodecTest,SessionMonitorServiceTest,SessionMonitorCandidateLoaderTest,SessionMonitorRepositoryTest,SessionMonitorControllerContractTest' test` — confirm expected compilation/assertion failures before implementation.
3. Minimal GREEN implementation (strict `code-review-spec`: methods ≤20 code lines, multi-line Chinese Javadoc with `@param`, `@return`/`@throws` as applicable, `@author lvdaxianer@yeah.net`, `@date 2026-12-26`, `if` branch Chinese comments, collection initial capacities, no bare `return null`, `Set.of`/`List` constants extracted):
   - Constants: `RECENT_KEYS_MAX = 10`, key prefixes reused from `WORKSPACE_KEY_PREFIX` / `QUICK_KEY_PREFIX`.
   - Codec parses UUID from suffix; provides `normalize(List<String> raw)` returning `List<String>` of canonical keys (prefix + UUID lowercase via `uuid.toString()` — note caller keys may be lowercase UUID; canonicalize via parsed UUID `toString()` so key matches candidate `.key()`!). Also methods `workspaceIds(List<String> canonicalKeys)`, `quickIds(List<String> canonicalKeys)`, `isValidSizeOrThrow` or service checks `raw` non-null non-blank count ≤10 (check both raw element count and normalized size so `11` malformed junk values also rejected if raw list size >10 — service rejects `raw.size() > 10`).
   - Repository `IN` JPQL queries with exact same ownership predicates and `Pageable` limit.
   - `SessionMonitorService`: 3-arg `list` delegates to 4-arg `list(actor, page, size, List.of())`; 4-arg validates bounds and `recentKeys` raw size ≤10, builds `SessionMonitorQuerySpec` with canonical recent keys, aggregates deduplicated `mergeCandidates` list, maps `recentItems` by `byKey` map in canonical key order.
4. Update `apis/session-management.md` section 7: query table (`recentKeys` optional, ≤10, comma/repeated), response field `recentItems` example, curl example unchanged or additional snippet, error `400` on >10 keys. Check REST doc rules (RESTful query filter metadata in query params).
5. Run broader verification:
   - Focused Maven suite above + `SessionMonitorAuthorizationTest` + `ConversationSession*Test` + `SessionBinding*Test` (or `mvn -f backend/pom.xml -Dtest='SessionMonitor*Test,*SessionBinding*Test' test`).
   - `openspec validate session-mini-card-active-recent-groups --strict`, `git diff --check`.
6. Audit against plan and `code-review-spec` (output checklist report in task notes/response), mark only `1.1` `[x]`, verify staged secret/artifact cleanliness, commit Chinese Conventional Commit with footer `Refs: OpenSpec session-mini-card-active-recent-groups task 1.1`.
7. From original checkout merge `--no-ff` into `develop`, verify `git merge-base --is-ancestor`, remove T1 worktree and branch.

---

### Task 2: Frontend recent-opened tracking and dual-group mini card (OpenSpec `2.1`)

**Boundary and dispatch:**
- Branch / worktree: `features/✅CHG-028-T2--小卡片双分组与最近打开` from updated `develop`, `.source_branch` verified.
- Module-oriented owner: `frontend/src/modules/session-focus/` plus i18n strings, mock handler and its E2E.
- Dispatch decision: main agent executes directly in T2 worktree (same cwd-safety rationale).
- Allowed files:
  - Create: `frontend/src/modules/session-focus/recent-opened.ts`, `recent-opened.spec.ts`, `mini-card-groups.ts`, `mini-card-groups.spec.ts`
  - Modify: `frontend/src/modules/session-focus/constants.ts`, `types.ts`, `api.ts`, `api.spec.ts`, `monitor.store.ts`, `monitor.store.spec.ts`, `components/SessionFocusMiniCard.vue`, `components/SessionFocusMiniCard.spec.ts`, `components/SessionFocusDock.vue`, `components/SessionFocusDock.spec.ts`, `frontend/src/i18n/zh.ts`, `frontend/src/i18n/en.ts` (and `index.spec.ts` only if key-count asserted), `frontend/src/mock/handlers/session-monitor.handlers.ts` (+ spec), `frontend/tests/e2e/session-focus-dock.spec.ts`
  - Update: `openspec/changes/session-mini-card-active-recent-groups/tasks.md` (only `2.1`)
- Out of scope: `backend/`, `nexum-runtime/`, chat bubble/composer customization.

**Steps:**
1. RED tests:
   - `recent-opened.spec.ts`: per-owner storage key isolation, `recordOpen` dedupes and moves to front, caps persisted entries at 20, ignores invalid target keys, restores valid persisted entries on reload, `topKeys(5)` order.
   - `mini-card-groups.spec.ts`: 5 active cap & order, 5 recent cap & requested order, excludes keys in active group, total ≤10, `recentItems` optional/undefined safe.
   - `monitor.store.spec.ts` & `api.spec.ts`: store passes top recent keys as 4th arg to `fetchMonitors` when provider returns non-empty and falls back to 3 args when empty; commits `recentItems` without flicker reference reuse; `api.ts` sends comma-joined `recentKeys` only when non-empty.
   - `SessionFocusMiniCard.spec.ts` (update old 12 RUNNING expectation to new 5-active rule): asserts two labelled groups, active ≤5, recent ≤5, total ≤10, badge sum, list CSS `overflow-y: auto` and bounded `max-height`, empty hides card.
   - `SessionFocusDock.spec.ts`: records drawer opens into recent tracker; visiting `/workspaces/:id/session` and `/sessions?session=...` records respective keys; clicking a recent-only item opens drawer with title/status via `findMonitorItem`.
   - Mock handler test for `recentKeys` → `recentItems` ordering.
2. Run focused Vitest RED.
3. Implement minimal GREEN, update `zh.ts`/`en.ts` (`sessionFocus.groupActive`, `sessionFocus.groupRecent`), mock handler `recentKeys`/`recentItems`, and E2E test additions in `session-focus-dock.spec.ts`:
   - Existing tests must keep passing (adjust row-count assertions from fixed `>0 ≤10` to also check group headers and ≤10 total).
   - New/updated E2E assertions: open a session beyond top 5 active or visit `/sessions?session=...`, verify「最近打开」group appears with expected row; assert `.session-mini-card__list` computed `overflowY` is `auto` or `scroll` and bounded `max-height`, and with enough rows `scrollHeight > clientHeight` when >visible rows exist (seed enough via mock or UI).
4. Full frontend verification: `npm run test:unit`, `npm run typecheck`, `npm run build`, Playwright E2E with temporary untracked `playwright.focus.config.ts` pointing `executablePath` to `/Users/lvdaxianer/Library/Caches/ms-playwright/chromium_headless_shell-1260/chrome-headless-shell-mac-arm64/chrome-headless-shell` (delete temp config after).
5. Audit + `code-review-spec` + strict OpenSpec validate, mark `2.1` `[x]`, commit with footer `Refs: OpenSpec session-mini-card-active-recent-groups task 2.1`, merge to `develop`, cleanup T2 worktree/branch.

---

### Task 3: Final verification and OpenSpec archive

- New pure-Chinese suffix branch `features/✅CHG-028-T3--归档小卡片分组规格` in worktree, `.source_branch` verified.
- Run `openspec archive session-mini-card-active-recent-groups --yes --json`, verify main spec updated and `openspec validate --archived --strict` passes.
- Fresh Maven focused monitor tests, frontend full unit/typecheck/build and E2E, remove temp files, commit archive, merge to `develop`, cleanup worktree and branch.
