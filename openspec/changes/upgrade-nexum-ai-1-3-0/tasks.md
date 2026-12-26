# Tasks

## 1. Runtime upgrade

- [x] 1.1 Upgrade `nexum-runtime` to exact `nexum-ai@1.3.0` with lockfile update, goal-mode `activateGoalMode` explicit-deny protection, dynamic model-backed `goalVerifier` with bounded recovery and abort passthrough, `attachmentMaxFileBytes` mapping, runtime README and `apis/delivery.md` version sync, and passing `bun run typecheck` plus `bun test src test`

## 2. Frontend and bridge upgrade

- [ ] 2.1 Upgrade `frontend` to exact `nexum-ai@1.3.0` with lockfile update, allow `GET /api/experimental/nexum/attachment-limits` in `NexumRuntimePathPolicy`, remove fixed textarea height overrides in `AgentChatSurface.vue`, add adapter passthrough and bridge policy tests, update focus-drawer E2E stubs and native composer height assertion, sync remaining version docs, and pass Maven focused tests, frontend unit tests, typecheck, build and E2E

## Workflow follow-up

- Complete per-task audits, code review checks and atomic commits, merging each task branch back to `develop`.
- Archive this OpenSpec change with the CLI after both tracked tasks and final cross-package verification are complete, then merge the archive branch to `develop`.
