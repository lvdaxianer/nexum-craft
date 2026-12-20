# Tasks

## 1. Batch upload contract

- [x] 1.1 Add a service regression test for a personal upload that produces multiple Skill resources and verify every result remains in the returned list with immediate usable state.
- [x] 1.2 Change the personal upload service and controller to preserve, audit, and serialize the complete batch result; verify the service and controller regression tests pass.
- [x] 1.3 Update the Skill API documentation with the personal batch response and per-resource audit behavior; verify the endpoint, envelope, and review-state examples match the implementation.

## 2. Verification

- [x] 2.1 Run focused backend tests, the full backend test suite, `git diff --check`, and strict OpenSpec validation; verify all required checks pass without unrelated file changes.
- [x] 2.2 Perform a code review against the spec delta and design, then record the review result in the task evidence before marking the change complete.

## Review evidence

- No blocking findings: personal upload still delegates to the existing atomic `uploadBatch` path; the controller now maps and audits the complete successful result list; marketplace review behavior and session synchronization are unchanged.
- Verification: focused upload/controller tests, full backend suite (`504` passed), `git diff --check`, and `openspec validate personal-skill-upload-batch-parity --strict` passed.

## Workflow follow-up

- Archive the change after implementation, review, and verification gates pass.
- Merge the task branch into `develop`, remove the task worktree and branch, and verify the integration checkout is clean.
