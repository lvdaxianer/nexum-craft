# Tasks

## 1. Session personal Skill version check and manual sync

- [x] 1.1 Add a server-backed current-user personal Skill version refresh, update marketplace/session state after a confirmed sync, and wire quick-session and workspace-session entry/switch flows to show a non-blocking manual sync prompt only for an empty or mismatched version; add focused tests proving equal versions do not sync, mismatches wait for the click, successful clicks update the version, failures remain retryable, and stale target results are ignored.

## Workflow follow-up

- Run focused frontend tests first in RED/GREEN order, then type-check/build and OpenSpec strict validation.
- Complete code review, frontend interaction review, plan-implementation audit, per-task audit, commit, merge into `develop`, and archive the OpenSpec change after all gates pass.
