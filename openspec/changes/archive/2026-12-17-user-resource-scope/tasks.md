# Tasks

## 1. Ownership model and migration

- [x] 1.1 Add project owner persistence, index, startup backfill to the built-in platform administrator, and authenticated-owner assignment for new projects.
- [x] 1.2 Add focused migration, entity, repository, and bootstrap tests for owner backfill, idempotency, and new project ownership.

## 2. Scoped backend resource access

- [x] 2.1 Add a shared current-user/platform-admin scope decision and apply it to project and workspace list/detail/mutation boundaries.
- [x] 2.2 Apply the same scope to session queries, session bridges, tags, tasks, snapshots, versions, files, terminal, and sync operations.
- [x] 2.3 Make dashboard stats, projects, and activities use the authenticated actor and the same scope.
- [x] 2.4 Add cross-user and administrator integration/service tests proving ordinary-user isolation, administrator full visibility, and safe `NOT_FOUND` behavior.

## 3. Verification and closeout

- [x] 3.1 Run backend tests, frontend typecheck/unit tests, OpenSpec validation, and real login verification for two users plus the administrator.
- [x] 3.2 Complete code review, per-task audit, archive the OpenSpec change, commit, merge into `develop`, and remove the clean task worktree and branch.
