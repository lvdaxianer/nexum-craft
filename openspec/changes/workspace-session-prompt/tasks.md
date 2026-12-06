# Tasks

## 1. Prompt foundation

- [x] 1.1 Add the standalone TXT template and structured directory catalog for `references`, `artifacts`, `git`, and `other`, including default Git ignore patterns; verify catalog tests cover managed/unmanaged policies.
- [x] 1.2 Add the server-side prompt renderer with explicit placeholder validation and workspace-derived dynamic context; write RED tests first, then verify rendered content and safe failure behavior.

## 2. Workspace scope integration

- [ ] 2.1 Create `other/` for every workspace and route manifest/sync/diff/recovery scope discovery through the catalog; include Git files while filtering `.git`, generated directories, and `.gitignore` entries.
- [ ] 2.2 Update workspace version/recovery tests and API documentation for three managed scopes and one unmanaged scope; verify cross-scope boundaries.

## 3. Runtime injection

- [ ] 3.1 Extend the session request/gateway contract to compose built-in and optional user prompt content and send the result to Runtime without exposing physical paths to the browser.
- [ ] 3.2 Add gateway contract and provisioning/session tests for payload ordering, dynamic values, missing template failures, and idempotent session reuse.

## 4. Verification and delivery

- [ ] 4.1 Run focused RED/GREEN tests, backend full test suite, frontend unit/typecheck/build, OpenSpec strict validation, diff hygiene and secret/artifact checks.
- [ ] 4.2 Perform code/domain review, update the implementation plan and task markers, commit, merge into `develop`, clean the task worktree, and push only after user asks.
