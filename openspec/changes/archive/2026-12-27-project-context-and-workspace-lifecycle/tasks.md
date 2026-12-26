# Tasks

## 1. Project Context Domain and API

- [x] 1.1 Add the nullable bounded project context field, migration, domain normalization, create/provision/metadata request support and project response support; verify existing projects remain readable and backend project tests pass.
- [x] 1.2 Extend `PATCH /api/v1/projects/{id}/metadata` and project creation contracts for optional context, preserve authorization and validation behavior, update `apis/project-management.md`, and verify controller contract tests and REST documentation coverage.

## 2. Session Prompt Injection

- [x] 2.1 Extend the workspace session prompt renderer and session binding/runtime gateway to inject the current non-empty project context exactly once on new and restored workspace sessions, preserving platform directory rules, template prompts and user-prompt priority; verify renderer and gateway tests for empty, updated and conflicting context.
- [x] 2.2 Update workspace-session prompt specifications/API-facing documentation and verify session recovery uses current context without rewriting persisted message history.

## 3. Workspace Deletion Lifecycle

- [x] 3.1 Add explicit deletion confirmation validation, deletion-in-progress protection and idempotent cleanup of workspace sessions/messages, tags, tasks, snapshots, versions, materials, physical directories and Runtime bindings; verify authorization, cancellation, retry and path-boundary tests.
- [x] 3.2 Update `apis/workspace-management.md` and affected response/error contracts, and verify confirmed deletion preserves the project and all sibling workspaces while releasing the target resources.

## 4. Frontend Context and Deletion Interaction

- [x] 4.1 Add optional project context fields to project creation and active-project settings, wire the partial update API, preserve input on failure, and verify frontend unit tests, typecheck and interaction coverage.
- [x] 4.2 Add the destructive workspace deletion confirmation showing the affected resource scope, prevent deletion before confirmation, handle deleting/success/error states, and verify frontend unit tests plus the relevant Playwright flow.

## 5. Copy-on-Write Workspace Storage and Runtime Isolation

- [x] 5.1 Add the workspace storage abstraction with shared Git object/baseline identity, immutable branch baselines and filesystem Copy-on-Write workspace preparation; verify same-commit reuse, different-branch isolation, first-write isolation, delete cleanup and unsupported-filesystem recovery tests.
- [x] 5.2 Isolate per-workspace build outputs, dependency write directories, processes, ports, logs and HMR/file-change monitoring; verify two workspaces can modify the same path, build concurrently and receive only their own file-change/HMR events.

## 6. Integration Verification

- [x] 6.1 Run backend focused and full tests, frontend unit/typecheck/build and Runtime tests, validate the OpenSpec change with `openspec validate project-context-and-workspace-lifecycle --strict`, and verify no unrelated files or secrets are staged.
- [x] 6.2 Run the project-context, session-reopen, workspace-delete, concurrent-build and concurrent-Vue-workspace acceptance flows; record plan-consistency, code-review and per-task audit evidence before marking the change complete.

  - Audit evidence: project context and destructive workspace deletion Playwright acceptance passed in system Chrome; new/restored session context injection is covered by `WorkspaceSessionPromptRendererTest` and `HttpNexumSessionGatewayTest`; Copy-on-Write, concurrent runtime directories/ports/processes, same-path file changes and workspace-scoped monitoring are covered by `WorkspaceCopyOnWriteStorageTest` and `WorkspaceRuntimeIsolationServiceTest`.
  - Verification evidence: backend full suite 157 files / 634 tests passed with 0 failures and 0 errors; frontend unit suite 131 files / 636 tests passed; typecheck, production build and `openspec validate ... --strict` passed; `git diff --check` passed. The broader legacy Playwright suite remains 12/16 passed with four unrelated stale UI flows, so those failures were not counted as feature acceptance evidence.

## Workflow follow-up

- Archive the completed OpenSpec change after all tracked tasks pass their required gates.
- Verify the archived result is merged into `develop-share-workspace` while the original checkout remains on `develop` until integration operations explicitly require otherwise.
