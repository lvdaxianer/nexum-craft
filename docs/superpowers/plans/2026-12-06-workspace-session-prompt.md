# Workspace Session Prompt Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make every workspace session receive a standalone TXT-based, dynamically rendered directory prompt while managing `references`, `artifacts`, and `git`, and keeping `other` unmanaged.

**Architecture:** A backend directory catalog is the single policy source for workspace layout, managed scopes, and ignore rules. A classpath TXT template is rendered by a dedicated service using server-owned workspace metadata; the session gateway composes that immutable built-in prompt before any optional user prompt and sends it through the Runtime bridge.

**Tech Stack:** Spring Boot, Java records/services, classpath resources, JUnit 5/AssertJ/Mockito, existing Nexum HTTP bridge, existing workspace manifest/sync/version/recovery services.

---

### Task 1: Add the standalone prompt template and directory catalog

**Files:**
- Create: `backend/src/main/resources/prompts/workspace-session-system.txt`
- Create: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceDirectoryDefinition.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceDirectoryCatalog.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceIgnoreRules.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/workspace/service/WorkspaceDirectoryCatalogTest.java`

- [ ] **Step 1: Write the failing catalog test**

  Assert that the catalog returns `references`, `artifacts`, and `git` as managed/versioned/recoverable, returns `other` as writable but unmanaged, and returns the fixed Git exclusions including `.git`, `target`, and `node_modules`.

- [ ] **Step 2: Run the focused test to verify it fails**

  Run `mvn -q -Dtest=WorkspaceDirectoryCatalogTest test` in `backend`.
  Expected: compilation failure because the catalog types do not exist.

- [ ] **Step 3: Implement the catalog and TXT template**

  Use immutable records and a single catalog list. Keep scope names as relative paths and expose predicates for managed/versioned/recoverable directories. Make ignore rules path-segment aware so `git/target` and nested `git/*/target` are excluded without excluding a business file named `target-notes.md`.

- [ ] **Step 4: Run the focused test**

  Run `mvn -q -Dtest=WorkspaceDirectoryCatalogTest test`.
  Expected: PASS.

- [x] **Step 5: Commit**

  Commit with `✨ feat(session): 增加工作区目录策略和提示词模板` and footer `Refs: OpenSpec workspace-session-prompt task 1.1`.

### Task 2: Implement dynamic prompt rendering

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceSessionPromptRenderer.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceSessionPrompt.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/workspace/service/WorkspaceSessionPromptRendererTest.java`

- [ ] **Step 1: Write the failing renderer tests**

  Cover template loading, replacement of `workspaceName`, `workspaceId`, `workspacePath`, `projectType`, `scenario`, `directoryRules`, and `ignoreRules`; assert no `{{` remains. Add a missing-value/unknown-placeholder test that expects a stable configuration exception.

- [ ] **Step 2: Run the focused test**

  Run `mvn -q -Dtest=WorkspaceSessionPromptRendererTest test`.
  Expected: compilation failure before the renderer exists.

- [ ] **Step 3: Implement the renderer**

  Read the resource using UTF-8, validate placeholders against a fixed allow-list, render only server-owned workspace values, and return a value object that separates the built-in prompt from an optional custom prompt. Do not log the full rendered prompt.

- [ ] **Step 4: Run the focused test**

  Run `mvn -q -Dtest=WorkspaceSessionPromptRendererTest test`.
  Expected: PASS.

- [x] **Step 5: Commit**

  Commit with `✨ feat(session): 渲染工作区会话内置提示词` and footer `Refs: OpenSpec workspace-session-prompt task 1.2`.

### Task 3: Apply directory policy to workspace layout and managed file flows

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceManagementService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceManifestBuilder.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceSyncService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceDiffService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceRecoveryService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceCheckpointService.java`
- Test: existing workspace layout/manifest/sync/diff/recovery tests plus new focused policy tests

- [ ] **Step 1: Add failing scope tests**

  Assert that workspace creation creates `other/`, Git workspaces create `git/`, `git/README.md` is included, `git/target/classes/App.class` and `git/node_modules/pkg/index.js` are excluded, and `other/note.txt` never enters a manifest or sync entry.

- [ ] **Step 2: Run the focused workspace tests**

  Run `mvn -q -Dtest='Workspace*Test' test`.
  Expected: failures showing missing `other/` and Git/ignore policy support.

- [ ] **Step 3: Implement catalog-backed scope discovery and filtering**

  Replace duplicated managed-scope constants with the catalog. Preserve `WorkspacePathBoundary` checks, apply ignore filtering before manifest and outbox creation, and keep each scope's baseline/version numbering independent.

- [ ] **Step 4: Run focused and broader backend tests**

  Run `mvn -q -Dtest='Workspace*Test' test`, then `mvn -q test` in `backend`.
  Expected: PASS.

- [x] **Step 5: Commit**

  Commit with `✨ feat(workspace): 扩展受管目录并排除生成文件` and footer `Refs: OpenSpec workspace-session-prompt tasks 2.1-2.2`.

### Task 4: Inject the rendered prompt into Runtime session creation

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/NexumSessionRequest.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/HttpNexumSessionGateway.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectProvisioningService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/SessionBindingService.java`
- Modify: `backend/src/test/java/com/nexumcraft/platform/session/service/HttpNexumSessionGatewayTest.java`
- Modify: relevant provisioning/session tests and `docs/nexum-runtime-springboot-protocol.md`

- [ ] **Step 1: Write failing gateway contract tests**

  Capture the Runtime POST body and assert it contains the rendered built-in prompt, dynamic workspace path, and a user prompt only after a clear additive delimiter. Assert the browser-facing request cannot supply a physical path or replace the built-in prompt.

- [ ] **Step 2: Run focused gateway tests**

  Run `mvn -q -Dtest=HttpNexumSessionGatewayTest test`.
  Expected: failures because the session request has no prompt context and the payload has no system prompt.

- [ ] **Step 3: Implement server-side composition**

  Add the renderer dependency to the gateway/request construction, pass the workspace entity-derived path and scenario, and send one Runtime-supported system/instructions field. Keep user prompt optional and normalized; on existing binding reuse, do not create a second session.

- [ ] **Step 4: Run focused and provisioning tests**

  Run `mvn -q -Dtest='*Session*Test,*Provisioning*Test' test`, then `mvn -q test`.
  Expected: PASS.

- [ ] **Step 5: Commit**

  Commit with `✨ feat(session): 注入工作区内置会话提示词` and footer `Refs: OpenSpec workspace-session-prompt task 3.1-3.2`.

### Task 5: Verify, audit, and integrate

**Files:**
- Modify: `openspec/changes/workspace-session-prompt/tasks.md`
- Modify: API/runtime/operations docs if implementation reveals contract changes

- [ ] **Step 1: Run all verification commands**

  Run `mvn -q test`, `npm run test:unit`, `npm run typecheck`, `npm run build`, `openspec validate --specs --strict`, and `git diff --check`.

- [ ] **Step 2: Review implementation against design and domain rules**

  Check path boundaries, prompt redaction, error handling, retry/idempotency, logging, API/runtime contract consistency, and the requirement that `other` is never monitored.

- [ ] **Step 3: Mark OpenSpec tasks and commit the audit**

  Mark only verified tasks complete and commit with `✅ test(session): 完成会话提示词集成验收` and footer `Refs: OpenSpec workspace-session-prompt task 4.1-4.2`.

- [ ] **Step 4: Merge and clean up**

  From the clean `develop` worktree, merge the task branch with `--no-ff`, verify ancestry and clean state, remove only this completed task worktree/branch, and leave `develop` checked out. Do not push unless requested.
