# Nexum AI 1.3.0 Upgrade Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade `nexum-ai` from `1.2.0` to exact `1.3.0` in `nexum-runtime` and `frontend` while preserving platform security and native Chat Surface behavior.

**Architecture:** Keep dependency pinning via npm exact versions and lockfiles. Adapt at the Runtime composition layer (Goal-mode permission broker wrapper, model-backed Goal verifier, server attachment option) and the Spring bridge read-only whitelist, with zero patches inside `node_modules` and zero new environment variables.

**Tech Stack:** Bun 1.5 (`/Users/lvdaxianer/.bun/bin/bun`), TypeScript, `nexum-ai@1.3.0`, Spring Boot / Java 21 Maven, Vue 3 + Vitest + Playwright.

---

### Task 1: Upgrade `nexum-runtime` to `nexum-ai@1.3.0` (OpenSpec `1.1`)

**Boundary and dispatch:**
- Branch / worktree: `features/✅CHG-027-T1--升级运行时依赖版本`, `.claude/worktrees/features/✅CHG-027-T1--升级运行时依赖版本`, `SOURCE_BRANCH=develop` in `.source_branch`.
- Module-oriented owner: Runtime composition and goal-mode permission/verification boundary.
- Owned responsibility: runtime dependency upgrade, broker `activateGoalMode`, Goal verifier, server attachment option mapping, runtime README and `apis/delivery.md` version sync.
- Allowed files:
  - Modify: `nexum-runtime/package.json`, `nexum-runtime/package-lock.json`, `nexum-runtime/src/runtime-factory.ts`, `nexum-runtime/src/server.ts`, `nexum-runtime/src/goal-mode-permission-broker.ts`, `nexum-runtime/README.md`, `apis/delivery.md`
  - Create: `nexum-runtime/src/goal-verifier.ts`, `nexum-runtime/test/goal-verifier.test.ts`, `nexum-runtime/test/runtime-version.test.ts` (or version assertion in existing test)
  - Modify test: `nexum-runtime/test/goal-mode-permission-broker.test.ts`
  - Update: `openspec/changes/upgrade-nexum-ai-1-3-0/tasks.md` (only `1.1` after gates pass)
- Out of scope: `frontend/`, `backend/`, `.env.example`, files inside `node_modules/nexum-ai`.
- Dispatch decision: execute directly from the main agent inside the task worktree (all Bash calls pass explicit `cwd`, all Edit/Write use absolute paths) to avoid subagent default-cwd writes landing in the original checkout and to keep a single shared composition boundary atomic.

**Steps:**
1. Write failing tests first:
   - `package.json` `nexum-ai` equals `'1.3.0'`.
   - `activateGoalMode` replies `deny` to a pending request matching an explicit `deny` rule and `allow_once` to others; ignores `NexumPermissionError('not_found')` from concurrent settlement; delegates other errors.
   - Goal verifier: passes parsed JSON (`passed`/`incomplete`/`failed` with summary/evidence, strips code fences), handles non-string/assistant optional content and skips system messages, returns `incomplete` + `recoverable: true` on malformed JSON or non-abort model errors, aborts promptly / rethrows when external signal is aborted, and resolves the model dynamically per call (via injected `model` factory or `modelConfig` stub).
2. Run `bun test test/goal-mode-permission-broker.test.ts test/goal-verifier.test.ts` in `nexum-runtime/` and confirm expected RED.
3. Run `npm install --save-exact nexum-ai@1.3.0 --no-audit --no-fund` in `nexum-runtime/`.
4. Implement minimal GREEN:
   - `goal-mode-permission-broker.ts`: implement `activateGoalMode` using `fallbackBroker.list`, one `policyStore.list()`, `evaluateNexumPermissionPolicy` on mapped `ToolRequest`, `fallbackBroker.reply`, and idempotent `not_found` handling (methods ≤20 code lines).
   - `goal-verifier.ts`: export `createDeliveryGoalVerifier(options: { modelConfig: NexumModelConfigStore; timeoutMs?: number; modelPort?: ModelPort })` using `createNexumConfiguredModelPort` when `modelPort` not provided (injectable for deterministic unit tests). Bound transcript to non-system last 24 messages × 1500 chars, cap evidence at 20 × 500 chars, summary non-empty and ≤1000 chars. Combine `input.signal` with timeout timer and always clean up timer/listener; rethrow when `input.signal.aborted`.
   - `runtime-factory.ts`: pass `goalVerifier: createDeliveryGoalVerifier({ modelConfig: persistence.modelConfig })` in both `createLocalRuntime` branches.
   - `server.ts`: pass `attachmentMaxFileBytes: attachmentMaxResourceBytes` when `attachmentMaxResourceBytes` is set (keep `attachmentMaxResourceBytes` for backward compat or map cleanly).
5. Verify GREEN and broader checks:
   - `/Users/lvdaxianer/.bun/bin/bun run typecheck` and `/Users/lvdaxianer/.bun/bin/bun test src test` in `nexum-runtime/` all pass.
   - Update `nexum-runtime/README.md` (`nexum-ai@1.3.0`, Goal verifier & permission note, attachment single-file limit) and `apis/delivery.md` (`1.3.0`).
6. Audit plan consistency and `code-review-spec`, delete temporary `.inspect-1.3.0/` and `.inspect-upstream-repo/` directories, mark only `1.1` `[x]` in `tasks.md`, run `openspec validate upgrade-nexum-ai-1-3-0 --strict` and staged secret/artifact checks, commit precisely staged files with Chinese Conventional Commit (`✨ feat(runtime): 升级 nexum-ai 至 1.3.0`, footer `Refs: OpenSpec upgrade-nexum-ai-1-3-0 task 1.1`).
7. From the original checkout (`cwd=/Users/lvdaxianer/workspace/my/project/nexum-craft`), `git merge --no-ff` into `develop`, verify `git merge-base --is-ancestor`, then remove the T1 worktree and branch.

---

### Task 2: Upgrade `frontend` and Spring bridge (OpenSpec `2.1`)

**Boundary and dispatch:**
- Branch / worktree: `features/✅CHG-027-T2--升级前端依赖与桥接` created from updated `develop`, `.source_branch` = `SOURCE_BRANCH=develop` verified with `cat`, excluded via gitdir `info/exclude`.
- Module-oriented owner: frontend Chat Surface integration and bridge read-only path policy.
- Owned responsibility: frontend `nexum-ai@1.3.0` + lockfile, `NexumRuntimePathPolicy` whitelist, `AgentChatSurface.vue` height overrides removal, adapter passthrough tests, focus-drawer E2E stubs/assertions, `HttpNexumSessionGateway` stale comment, remaining `1.2.0` docs.
- Allowed files:
  - Modify: `frontend/package.json`, `frontend/package-lock.json`, `frontend/src/components/chat/AgentChatSurface.vue` (or exact path confirmed by search), `backend/src/main/java/com/nexumcraft/platform/common/nexum/NexumRuntimePathPolicy.java`, `backend/src/main/java/com/nexumcraft/platform/session/service/HttpNexumSessionGateway.java` (comment only), `docs/operations/physical-machine-deployment.md`, `apis/audit.md`, `apis/session-management.md` (only if bridge whitelist documented), `frontend/tests/e2e/session-focus-dock.spec.ts`
  - Modify/add tests: `backend/src/test/...` policy/bridge tests and `frontend/src/**` unit tests
  - Update: `openspec/changes/upgrade-nexum-ai-1-3-0/tasks.md` (only `2.1` after gates pass)
- Out of scope: `nexum-runtime/` files, Spring Controller additions, custom chat UI implementation.
- Dispatch decision: execute directly from the main agent inside the T2 worktree for the same cwd-safety and single-boundary reasons.

**Steps:**
1. Run `npm ci` in `frontend/` for baseline. Write RED tests:
   - `NexumRuntimePathPolicy.isReadOnlyMetadataPath("/api/experimental/nexum/attachment-limits", "GET")` true, `"POST"` false, unknown path false.
   - `frontend/package.json` `nexum-ai` equals `'1.3.0'`.
   - Adapter wrappers (session/quick-session/chat-completion-notify/progress-hub where applicable) preserve `loadInteractions` and `loadAttachmentLimits`.
   - `AgentChatSurface` source/style test asserting no fixed `height: 38px` / `min-height: 36px` override remains on `.nexum-chat-composer textarea`.
2. Run RED commands (`mvn -f backend/pom.xml -Dtest=... test` and frontend `npm run test:unit -- ...`), confirm failure for the intended reason.
3. `npm install --save-exact nexum-ai@1.3.0 --no-audit --no-fund` in `frontend/`; apply minimal GREEN edits and doc updates.
4. Update `session-focus-dock.spec.ts` `stubNexumProtocolRequests` to serve `/api/experimental/nexum/attachment-limits` and session `interactions` using the `nexumEnvelope` shape (`meta.protocolVersion: 'nexum.runtime.v1'`), plus an assertion that the drawer composer textarea computed height is between 90 and 104px.
5. Run full verification: focused Maven bridge/policy/gateway tests, `npm run test:unit`, `npm run typecheck`, `npm run build`, Playwright E2E `session-focus-dock.spec.ts` using a temporary untracked `playwright.focus.config.ts` pointing to `/Users/lvdaxianer/Library/Caches/ms-playwright/chromium_headless_shell-1260/chrome-headless-shell-mac-arm64/chrome-headless-shell` (delete temporary config before commit).
6. Audit, `code-review-spec`, mark only `2.1` `[x]`, strict validate, commit and merge to `develop` sequentially, clean up T2 worktree/branch.

---

### Task 3: Final verification and OpenSpec archive (no production code changes)

- Create archive task branch with pure Chinese suffix (e.g. `features/✅CHG-027-T3--归档依赖升级规格`), `.source_branch` set and verified.
- Run `openspec archive upgrade-nexum-ai-1-3-0 --yes --json`; confirm main spec updated, `openspec validate --archived --strict` passes and the new main spec passes strict validation.
- Run fresh cross-package verification in the archive worktree (runtime `bun run typecheck` + `bun test src test`, focused Maven tests, frontend unit/typecheck/build and focus-drawer E2E), remove all temporary configs, commit archive and merge back to `develop`, clean up worktree and branch.
