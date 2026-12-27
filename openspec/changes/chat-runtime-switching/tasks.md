# Tasks

## 1. Runtime registry and adapter proxy

- [x] 1.1 Add the session runtime target contract and registry for `quick:<id>` and `workspace:<id>`, including activation, deactivation, lifecycle tokens, read-only metadata, and retryable status; verify focused unit tests cover replacing and clearing the active target.
- [x] 1.2 Add a stable Chat Protocol adapter proxy that forwards only to the active target, rejects calls while inactive, and exposes teardown/target changes without creating a second event subscription; verify focused adapter tests cover forwarding, inactive calls, and stale callback isolation.

## 2. Stable Chat Surface lifecycle

- [x] 2.1 Register the chat custom element before its first render, remove session-key remounting, and make adapter/session changes drive the existing Chat Surface lifecycle; verify `AgentChatSurface` tests cover delayed adapter assignment, session changes, and inactive-to-active recovery.
- [x] 2.2 Add the persistent runtime host and route slot bridge, including target-aware Teleport behavior and explicit cleanup when no session route is active; verify component tests prove one Chat Surface instance survives target changes and no duplicate front-end stream is created.

## 3. Quick session and workspace route integration

- [x] 3.1 Change the quick session page/pane to register its loaded session metadata and wrapped adapter with the runtime registry instead of rendering a page-owned Chat Surface; verify quick-session tests cover route switching, archived/read-only state, and history recovery.
- [x] 3.2 Change the workspace session page to register its binding immediately after it resolves, keep source preparation behavior intact, and render the shared runtime slot; verify workspace tests cover binding changes, stale binding responses, archived state, and task continuation after leaving.

## 4. Skill synchronization decoupling

- [ ] 4.1 Start personal Skill fingerprint/version synchronization independently after the chat target is registered, preserve pending/error/retry UI, and keep historical chat/state available while sync is pending or failed; verify tests cover matching-version skip, changed-version background sync, failure retry, and no false success.
- [ ] 4.2 Ensure session switching and SessionFocusDock navigation reuse the same runtime target path and do not mount an extra chat surface; verify route integration tests cover quick → workspace → quick and legacy focusSession redirects.

## 5. Integration verification

- [ ] 5.1 Run the full frontend unit suite, typecheck, production build, formatting/diff checks, and OpenSpec strict validation; record results and fix any regressions before marking the change complete.
- [ ] 5.2 Run browser-level switching verification with Network inspection for the path `workspace A → quick B → workspace C → quick B → workspace A`, proving at most one foreground chat SSE, no permanent loading state, persisted messages restored, and backend task progress retained.

## Workflow follow-up

- Archive the completed OpenSpec change after all task gates, review, and final audit pass.
- Merge every task branch into the recorded `develop` integration branch and verify the final integration checkout is clean.
