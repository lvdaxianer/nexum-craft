# Tasks

## 1. Resource detail loading

- [x] 1.1 Add project detail and project-scoped workspace API adapters plus mock GET handlers; verify adapter tests assert `/projects/{id}` and `/workspaces?projectId={id}` paths.
- [x] 1.2 Add ID-scoped project/workspace store loading state, error state, and stale-response guards; verify store tests cover success, failure, retry, and target isolation.

## 2. Business overlays

- [x] 2.1 Remove project-page workspace preloading and load project details/workspaces only from the opened project drawer; verify a closed drawer produces no scoped request and opening one produces the two expected requests.
- [x] 2.2 Load the current workspace by ID when the workspace drawer opens and mount snapshots only after the workspace target is available; verify loading, missing, failure, retry, and stale target behavior.
- [x] 2.3 Audit every remaining Dialog/Drawer/Popover and preserve or test its correct behavior: Skill versions load on open, while model edit, Skill upload/review, audit details, and confirmation overlays perform no extra read on open.

## 3. Documentation and verification

- [x] 3.1 Update project/workspace API docs and OpenSpec artifacts with the final request timing and mock boundary; verify `openspec validate dialog-lazy-loading --strict` passes.
- [x] 3.2 Run focused RED/GREEN tests, full frontend unit tests, typecheck, build, and applicable backend tests; record results before the per-task audit.

## Workflow follow-up

- Complete code-review-spec, frontend-interaction, backend-reliability, and plan-implementation consistency audits.
- Mark each completed task only after its focused verification passes, commit the task, merge into `develop`, and verify the worktree closure gate.
- Archive the OpenSpec change after final verification.
