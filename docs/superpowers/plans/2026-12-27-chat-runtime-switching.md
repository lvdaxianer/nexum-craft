# Chat Runtime Switching Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让项目工作区会话和快速会话复用一个可恢复的前台 Chat Surface，切换时释放旧 SSE 但保留 Runtime 任务，并将个人 Skill 同步从聊天恢复中解耦。

**Architecture:** `PlatformLayout` 持有 `SessionRuntimeHost`；页面只通过 runtime registry 注册 `quick:<id>` 或 `workspace:<id>` 目标并提供 slot。Host 使用稳定 adapter proxy 和 lifecycle token 驱动一个 `AgentChatSurface`，由 Nexum Chat Surface 负责 state/history hydrate、事件序号恢复和旧结果隔离。

**Tech Stack:** Vue 3 Composition API, Pinia, Vue Router, TypeScript, `nexum-ai/chat-surface`, Vitest, Vue Test Utils, Playwright。

---

### Task 1: Runtime registry and adapter proxy

**Files:**
- Create: `frontend/src/modules/session/session-runtime/session-runtime.ts`
- Create: `frontend/src/modules/session/session-runtime/session-runtime.spec.ts`
- Modify: `openspec/changes/chat-runtime-switching/tasks.md`

- [ ] **Step 1: Write the failing tests**

  Add tests for these observable behaviors:

  ```ts
  it('keeps only the newest target active', () => {
    const runtime = createSessionRuntime()
    runtime.activate({ key: 'quick:q1', sessionId: 'r1', adapter: firstAdapter })
    runtime.activate({ key: 'workspace:w2', sessionId: 'r2', adapter: secondAdapter })
    expect(runtime.activeTarget.value?.key).toBe('workspace:w2')
    expect(runtime.activeTarget.value?.sessionId).toBe('r2')
  })

  it('invalidates callbacks from a previous target', () => {
    const runtime = createSessionRuntime()
    const first = runtime.activate({ key: 'quick:q1', sessionId: 'r1', adapter: firstAdapter })
    runtime.activate({ key: 'quick:q2', sessionId: 'r2', adapter: secondAdapter })
    expect(runtime.isCurrent(first)).toBe(false)
  })

  it('releases the active target without cancelling the backend task', () => {
    const runtime = createSessionRuntime()
    runtime.activate({ key: 'quick:q1', sessionId: 'r1', adapter: firstAdapter })
    runtime.deactivate()
    expect(runtime.activeTarget.value).toBeNull()
    expect(firstAdapter.cancelRun).not.toHaveBeenCalled()
  })
  ```

- [ ] **Step 2: Run the focused test and verify it fails**

  Run: `cd frontend && npx vitest run src/modules/session/runtime/session-runtime.spec.ts`

  Expected: FAIL because `session-runtime.ts` and `createSessionRuntime` do not exist.

- [ ] **Step 3: Implement the minimal registry**

  Define a target with `key`, `sessionId`, `adapter`, `title`, `readOnly`, and `skillSyncState`; expose `activeTarget`, `activate`, `deactivate`, and `isCurrent`. `activate` increments a numeric lifecycle token and replaces the previous target. `deactivate` clears only local target state. Add multi-line Chinese JSDoc for new exported APIs.

- [ ] **Step 4: Add the stable proxy and run the focused test**

  Add `createSessionRuntimeAdapter(runtime)` that implements every `ChatProtocolAdapter` method by reading the current target at call time. It must throw a recoverable inactive-target error for calls without an active adapter and return the current adapter's async iterator for `subscribeEvents`. Run the same focused test; Expected: PASS.

- [ ] **Step 5: Run typecheck for the new module**

  Run: `cd frontend && npx vue-tsc --noEmit`

  Expected: exit code 0.

### Task 2: Stable Chat Surface lifecycle

**Files:**
- Modify: `frontend/src/components/chat/AgentChatSurface.vue`
- Modify: `frontend/src/components/chat/AgentChatSurface.spec.ts`
- Create: `frontend/src/modules/session/runtime/SessionRuntimeHost.vue`
- Create: `frontend/src/modules/session/runtime/SessionRuntimeHost.spec.ts`

- [ ] **Step 1: Replace the remount assertion with a stable-element failing test**

  Change the existing session-change test to assert that the `nexum-chat` DOM element is the same after changing `sessionId`; add an adapter-delayed test that sets the adapter after mount and asserts the element upgrades and receives it. Run `cd frontend && npx vitest run src/components/chat/AgentChatSurface.spec.ts`; Expected: the stable-element assertion FAILS against `:key` remounting.

- [ ] **Step 2: Implement stable custom-element registration and prop forwarding**

  Ensure `defineChatSurfaceElement()` runs before the first template render, remove `:key="props.sessionId"`, keep the element alive whenever a proxy adapter exists, and forward `session-id`/composer state through reactive properties. Preserve the pending state when no adapter is available.

- [ ] **Step 3: Run the focused surface tests**

  Run: `cd frontend && npx vitest run src/components/chat/AgentChatSurface.spec.ts`; Expected: all surface tests PASS and the element identity remains stable.

- [ ] **Step 4: Add host/slot failing tests and implement the host**

  Test that the host mounts one `AgentChatSurface`, switches the proxy session ID without replacing the component, deactivates to an empty slot, and does not call the target adapter's `cancelRun`. Implement `SessionRuntimeHost` with a single stable `AgentChatSurface` and slot-aware Teleport. Run: `cd frontend && npx vitest run src/modules/session/runtime/SessionRuntimeHost.spec.ts`; Expected: PASS.

### Task 3: Route integration

**Files:**
- Modify: `frontend/src/layouts/PlatformLayout.vue`
- Modify: `frontend/src/modules/session/components/SessionChatPane.vue`
- Modify: `frontend/src/modules/session/pages/SessionModePage.vue`
- Modify: `frontend/src/modules/session/pages/SessionWorkbenchPage.vue`
- Modify: `frontend/src/modules/session/pages/SessionModePage.spec.ts`
- Modify: `frontend/src/modules/session/pages/SessionWorkbenchPage.spec.ts`
- Modify: `frontend/src/modules/session/components/SessionChatPane.spec.ts`

- [ ] **Step 1: Add failing route integration tests**

  Assert that quick-session and workspace pages render a runtime slot instead of a page-owned `nexum-chat`, that changing the route registers the new target, and that leaving the session route deactivates the registry. Run the three focused test files; Expected: FAIL while the pages still own `AgentChatSurface`.

- [ ] **Step 2: Mount the host in `PlatformLayout` and add page slots**

  Render `SessionRuntimeHost` outside `RouterView`. Add one stable, named slot element to the quick-session chat body and workspace chat column. Preserve page headers, archived read-only panel, and metadata error states.

- [ ] **Step 3: Register quick-session targets**

  Keep the session metadata request in `SessionChatPane`, create the existing notification/autotitle wrapper, and call the registry with the stable quick target key as soon as metadata is available. Remove direct `AgentChatSurface` rendering and unregister on session change/unmount. Verify quick page tests PASS.

- [ ] **Step 4: Register workspace targets**

  Create the existing source-preparation/notification adapter immediately after `getSessionBindingRequest` returns for a non-archived binding. Register it before Skill sync completion. Keep archive/restore and source-preparation controls page-owned. Verify workspace page tests PASS.

### Task 4: Skill synchronization decoupling and focus navigation

**Files:**
- Modify: `frontend/src/modules/session/pages/SessionModePage.vue`
- Modify: `frontend/src/modules/session/pages/SessionWorkbenchPage.vue`
- Modify: `frontend/src/modules/session/stores/session.store.ts`
- Modify: relevant session store/page specs
- Modify: `frontend/src/modules/session-focus/components/SessionFocusDock.spec.ts` if needed

- [ ] **Step 1: Write failing synchronization tests**

  Cover matching fingerprint/version skipping the sync request, changed version starting sync after target registration, and sync rejection leaving the runtime slot/history available with an actionable retry state. Run the focused session tests; Expected: the pending/error cases fail because workspace currently returns before creating its adapter.

- [ ] **Step 2: Start sync independently and preserve target state**

  Split workspace loading into binding/target registration and background `syncWorkspacePersonalSkillsRequest`; preserve request serial guards so stale sync responses cannot update a newer workspace. Keep quick-session `syncPersonalSkills` independent of runtime activation. Do not change backend transaction or lock behavior.

- [ ] **Step 3: Verify focus navigation reuses the runtime**

  Add assertions for quick → workspace → quick navigation and legacy `focusSession` replacement: only the active slot receives the host, no drawer/second chat element is present, and current task monitor state remains visible. Run the focused page/focus tests; Expected: PASS.

### Task 5: Full verification and browser evidence

**Files:**
- Modify: `openspec/changes/chat-runtime-switching/tasks.md`
- Modify: `openspec/changes/chat-runtime-switching/*` only if verification exposes a genuine spec mismatch

- [ ] **Step 1: Run frontend unit tests**

  Run: `cd frontend && npm run test:unit`

  Expected: all existing and new tests pass with zero failures.

- [ ] **Step 2: Run typecheck, build, and diff checks**

  Run: `cd frontend && npm run typecheck && npm run build`; then `git diff --check`.

  Expected: all commands exit 0.

- [ ] **Step 3: Validate the OpenSpec change and review the implementation mapping**

  Run: `openspec validate chat-runtime-switching --strict`; inspect each requirement against the changed files and tests, then run the required code-review and frontend-interaction audits before committing.

- [ ] **Step 4: Run browser-level switching verification**

  Use the local app and Network panel to execute `workspace A → quick B → workspace C → quick B → workspace A`; record that the foreground chat has at most one SSE, old stream requests close, messages return from history, and a running task remains visible in `SessionFocusDock`.

- [ ] **Step 5: Commit and merge each task branch only after its audit passes**

  Use the repository commit convention, merge each task branch back into `develop`, verify ancestry and a clean worktree, then archive the completed OpenSpec change.
