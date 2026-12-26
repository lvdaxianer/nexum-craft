# Permission Confirmation PWA Notification Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver deduplicated, debounced, aggregated PWA permission-confirmation notifications when the browser window is hidden, fed by SSE `permission.requested` plus bounded `GET .../permission` compensation, with click navigating to native chat drawer approval.

**Architecture:** Pure scheduler (`permission-notify-scheduler.ts`) owns debounce/min-interval/max-wait/dedupe/reconcile logic with injected clock/timers/visibility. PWA-capable delivery added to `utils/system-notify.ts` (page Notification primary with click callback, SW fallback). HTTP pending gateway (`permission-notification-gateway.ts`) queries the existing Spring session bridge `/api/nexum/session/{id}/permission` (already allowed by `SESSION_PATH`). Controller (`permission-notification-controller.ts`) consumes hub SSE events and runs hidden-only bounded-concurrency compensation; mounted in `SessionFocusDock.vue`.

**Tech Stack:** Vue 3 + Pinia + TypeScript, `nexum-ai@1.3.0` (client/chat-surface), Vitest + happy-dom, Playwright (Chromium 1260 cached executable), `vite-plugin-pwa` (existing `generateSW` unchanged).

---

### Task 1: Scheduler, PWA delivery and gateway (OpenSpec `1.1`)

**Boundary and dispatch:**
- Branch / worktree: `features/✅CHG-029-T1--授权通知聚合与投递`, `.claude/worktrees/features/✅CHG-029-T1--授权通知聚合与投递` (absolute path under repo), `.source_branch` = `SOURCE_BRANCH=develop` and verified with `cat`, excluded in worktree gitdir `info/exclude`.
- Module-oriented owner: permission alert scheduling/delivery/HTTP gateway layer in `session-focus` + shared `system-notify` utility.
- Allowed files:
  - Create:
    - `frontend/src/modules/session-focus/permission-notify-scheduler.ts` and `.spec.ts`
    - `frontend/src/modules/session-focus/permission-notification-gateway.ts` and `.spec.ts`
  - Modify:
    - `frontend/src/utils/system-notify.ts` and its existing spec (`frontend/src/utils/system-notify.spec.ts` — check path)
    - `frontend/src/modules/session-focus/constants.ts`
    - `frontend/src/i18n/zh.ts`, `frontend/src/i18n/en.ts`
  - Update: `openspec/changes/permission-confirmation-pwa-notify/tasks.md` (only `1.1` after gates pass)
- Out of scope: `progress-hub.ts`, `SessionFocusDock.vue`, backend files, `vite.config.ts`, automatic approval on click.
- Dispatch decision: main agent executes directly in T1 worktree using explicit `cwd` and absolute Edit/Write paths (prior lessons: never run repo-scoped commands from parent `.claude/worktrees` cwd, never wrap side-effecting calls in Python conditional ternaries).

**Detailed API contracts to test first (RED):**
1. `computePermissionNotifyDelayMs(timing, config)`:
   - `timing: { now: number; batchStartedAt: number; latestReportAt: number; lastSentAt: number | null }`, `config: { debounceMs: number; minIntervalMs: number; maxBatchWaitMs: number }` → returns ms delay.
   - Trailing debounce: single item at t=0 with debounce 4000, maxWait 15000, lastSent null → delay 4000; after report at t=1000, now=2000 → delay 3000.
   - Min interval: lastSentAt=0 (at t=0 absolute use lastSentAt=1000, now=2000, minInterval 8000 → rateDue=9000; batchStartedAt=2000 latest=2000 → quietDue=6000, desired=6000, due=max(6000,9000)=9000 → delay 7000).
   - Starvation cap: batchStartedAt=0, now=12000, latestReportAt=12000, debounce=4000, maxWait=15000 → quietDue=16000, capDue=15000 → due=15000 → delay 3000.
2. `createPermissionNotificationScheduler(deps)`:
   - `report` multiple items from 3 sessions within debounce window → exactly one `onFlush` call after debounceMs with 4 deduplicated items; repeating same `requestID` twice yields 1 item; reporting an already-notified key later does NOT schedule another flush.
   - `reconcileTarget(targetKey, pending)` removes resolved items from batch (if batch becomes empty cancels timer, no flush) and adds new ones without re-reporting previously notified ones.
   - `removeRequest` and `clearTarget` remove specific or target items.
   - Window visible at timer fire (`isWindowHidden: () => false`) → `onFlush` NOT called, batch cleared and keys marked notified so later hidden does not flush stale batch.
   - `dismissBatch()` cancels pending timer.
3. `formatPermissionNotification(items)` (in `permission-notify-scheduler.ts` or view helper — use `translate` from `@/i18n`):
   - 1 item → title contains session title and i18n label, body contains action and truncated resource.
   - 4 items from 3 sessions → title contains `4`, body mentions distinct session titles.
4. `sendPwaSystemNotification(options)` in `utils/system-notify.ts`:
   - Returns false without constructing Notification when `Notification.permission !== 'granted'` or `localStorage['nexum.systemNotifyEnabled'] !== 'true'`.
   - When enabled & granted: constructs `window.Notification` with title/body/tag/icon, returns resolved `true`; invoking instance `onclick({ preventDefault(){} } as Event)` calls `window.focus` and `onClick` and `close`.
   - When `window.Notification` constructor throws → falls back to mocked `navigator.serviceWorker.ready` `showNotification` with same `tag` and resolves `true`.
5. `listSessionPendingPermissions(target, sessionId, options)` in `permission-notification-gateway.ts`:
   - WORKSPACE target builds URL `${resolveNexumBaseUrl('/api/v1/workspaces/<ws>/session/nexum')}/api/nexum/session/<runtimeId>/permission`; QUICK target builds `/api/v1/sessions/<quickId>/nexum` base and platform `sessionId` in path (Spring bridge rewrites).
   - Parses envelope `{ data: [{ id, action, resource, reason }] }` to `{ requestID: id, action, resource, reason }`; also tolerates `{ id: undefined, requestID }` fallback and ignores malformed items.
   - Non-2xx response or invalid envelope rejects (throws) so caller never mistakes failure for empty pending; passes `AbortSignal` and aborts on configured timeout (e.g. `timeoutMs: 50` with hanging mock fetch).
6. Native `replyPermission` contract test (can live in `permission-notification-gateway.spec.ts`):
   - Stub global `fetch` with vi.fn returning `{ ok: true, json: async () => ({ data: null, meta: { protocolVersion: 'nexum.runtime.v1' } }) }` (check `replyPermission` client `readData` — returns `payload.data` so `{ data: null }` or `{ data: {} }` fine), call `createSessionNexumAdapter('ws-1').replyPermission({ sessionID: 'rt-1', requestID: 'req-1', decision: 'allow_once' })` → assert fetch URL ends with `/api/nexum/session/rt-1/permission/req-1/reply`, method POST, JSON body `decision === 'allow_once'`.

**Steps:**
1. Write tests and run `npx vitest run` on the focused specs to confirm expected RED.
2. Implement minimal GREEN, run focused specs, `npm run typecheck`, `npm run test:unit` (full unit to catch `system-notify` regressions).
3. Run `code-review-spec` audit (method ≤20 code lines, JSDoc multi-line Chinese with `@param`/`@returns`/`@author`/`@date 2026-12-26`, `if` branch Chinese comments, new files comment ratio ≥40%, no bare `return null` — use `undefined`/Optional, file ≤350 lines, collection capacity where applicable), strict OpenSpec validate, mark only `1.1` `[x]`, commit `✨ feat(session-focus): 新增授权确认防抖调度与 PWA 通知投递` (footer `Refs: OpenSpec permission-confirmation-pwa-notify task 1.1`), merge `--no-ff` to `develop` from original checkout, cleanup T1 worktree/branch.

---

### Task 2: Hub SSE hook, hidden compensation and drawer click (OpenSpec `2.1`)

**Boundary and dispatch:**
- Branch / worktree: `features/✅CHG-029-T2--授权订阅补偿与跳转` from updated `develop` (pure Chinese suffix `授权订阅补偿与跳转`), `.source_branch` verified.
- Allowed files:
  - Create: `frontend/src/modules/session-focus/permission-notification-controller.ts` and `.spec.ts`
  - Modify: `progress-hub.ts`, `progress-hub.spec.ts`, `progress-hub-runtime.ts`, `components/SessionFocusDock.vue`, `components/SessionFocusDock.spec.ts`, `constants.ts` (compensation interval/concurrency/timeouts constants), `tests/e2e/session-focus-dock.spec.ts`, `openspec/changes/permission-confirmation-pwa-notify/tasks.md` (only `2.1`)
- Out of scope: backend, PWA strategy config, auto-approve.

**Steps:**
1. RED tests:
   - `progress-hub.spec.ts`: `onSessionEvent` called on `ingest` and `wrapAdapterWithTap` stream events, never after `dispose`.
   - `permission-notification-controller.spec.ts`:
     - `handleSessionEvent(key, permissionRequestedEvent)` parses `data.requestID` (or `id`) and feeds scheduler with `targetKey` and resolved `sessionTitle`; ignores missing `requestID`.
     - Hidden compensation tick: with fake timers & stubbed `fetchPending` returning different sessions' pending items, multiple sessions produce ONE aggregated notification on scheduler flush; `fetchPending` failure for one session does NOT remove its previously reported batch items; not called when window visible; respects `inFlight` overlap guard; bounded to max sessions (≤10).
     - Click callback navigates to `focusSession` (via injected `openTarget` spy).
   - `SessionFocusDock.spec.ts`: notification controller integration start/stop on mount/unmount with `enableMonitor` false/true (inject/mock controller factory or test via watch lifecycle hook cleanly without fragile module mocking).
2. Implement controller + `progress-hub` hook + runtime listener bridge + Dock wiring:
   - Controller options inject `fetchPendingForItem(item: SessionMonitorItem): Promise<PermissionAlertInput[]>` (implemented in controller factory default using `resolveHubTargetConnection` exported from `progress-hub-runtime.ts` + `listSessionPendingPermissions` with 60s cached binding per workspace or direct call reuse; keep function ≤20 lines by helpers), `resolveCandidates(): SessionMonitorItem[]`, `openTarget(targetKey: string): void`, `isWindowHidden()`, `isNotificationEnabled()`, plus timer/scheduler deps.
   - Dock mounts watch in setup or `onMounted` (only once per Dock lifetime): starts controller when authenticated (and `enableMonitor`), stops and disposes on unmount / logout (`watch(() => authStore.isAuthenticated, ...)`). `openTarget` handler checks `isTargetDisplayedInFullPage` → `focusExistingPageChat` else `router.push({ query: { ...route.query, [FOCUS_QUERY_PARAM]: targetKey } })`.
   - Pass `onSessionEvent` listener registration through `progress-hub-runtime.ts` (`setProgressHubSessionEventListener` cleared on `resetSessionProgressHub`) so hub SSE events reach controller without circular imports.
3. E2E in `session-focus-dock.spec.ts`:
   - Extend `stubNexumProtocolRequests` or add dedicated route handler in the new test for `GET .../permission` returning mutable pending array with 2 items from 2 different sessions (verify envelope `{ data, meta: { protocolVersion: 'nexum.runtime.v1' } }`).
   - `page.addInitScript` (in a dedicated test via `page.addInitScript` before `login`, or evaluate after login since Notification constructed at flush time) stubs `window.Notification` as a class with `permission: 'granted'`, `static instances: []`, constructor pushing to array with `close` and capturing `onclick`; set `localStorage.setItem('nexum.systemNotifyEnabled', 'true')`.
   - Override `document.visibilityState`/`hidden` to `'hidden'` via `Object.defineProperty` and dispatch `visibilitychange` → compensation runs → scheduler debounce flushes → `expect.poll` asserts `Notification.instances.length === 1` and body/title reflects both requests. Trigger `instances[0].onclick(...)` → drawer opens (`aside.session-focus-drawer` `.is-open`) and `focusSession` query present. Also assert notification click opens native `nexum-chat` element.
4. Run full unit tests, typecheck, build and Playwright E2E (temp `playwright.focus.config.ts` deleted after).
5. `code-review-spec` audit + strict OpenSpec validate, mark `2.1` `[x]`, commit (`Refs: OpenSpec permission-confirmation-pwa-notify task 2.1`), merge to `develop`, cleanup T2 worktree/branch.

---

### Task 3: Final verification and OpenSpec archive

- Pure Chinese branch `features/✅CHG-029-T3--归档授权通知规格`, `.source_branch` verified.
- `openspec archive permission-confirmation-pwa-notify --yes --json`, `openspec validate --archived --strict`, fresh unit/typecheck/build and E2E, commit archive, merge to `develop`, cleanup worktree/branch.
