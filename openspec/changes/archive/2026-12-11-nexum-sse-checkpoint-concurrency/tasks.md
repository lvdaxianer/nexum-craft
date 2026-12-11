# Tasks

## 1. Session event checkpoint concurrency

- [x] 1.1 **Task boundary and dispatch plan — Session bridge reliability**: Own `backend/src/main/java/com/nexumcraft/platform/session/{repository,service,domain,web}` and the matching session tests; implement only monotonic checkpoint persistence and committed-SSE error handling. Out of scope: Runtime protocol changes, frontend dependency changes, schema migrations, and unrelated Delivery bridge behavior. Dependencies: approved `proposal.md`, `design.md`, and the `platform/nexum-runtime-bridge` delta. Focused verification: `mvn -q -Dtest=SessionBindingServiceTest,SessionNexumBridgeServiceTest test`; broader verification: `mvn -q test`. Direct main-agent execution is selected because the change is a small shared backend boundary where a single owner is safer than overlapping delegation.
- [x] 1.2 **RED — persistence contract**: Add a failing repository/service test for duplicate, lower, and concurrent event sequence updates; verify it fails because the current read-modify-save path allows optimistic locking or sequence races.
- [x] 1.3 **GREEN — atomic checkpoint update**: Implement the platform/workspace-scoped conditional update, preserve version semantics, and make `recordEventSequence` idempotent; verify the focused persistence/service tests pass.
- [x] 1.4 **RED/GREEN — committed SSE boundary**: Add a failing bridge test that makes checkpoint persistence throw after an SSE event has been written, then implement safe continuation/close behavior and verify the event payload remains available without `HttpMessageNotWritableException`.
- [x] 1.5 **Review and broader verification**: Review the full task diff against `code-review-spec`, backend reliability checklist, and the modified OpenSpec requirement; run focused tests, `mvn -q test`, and the relevant frontend unit/build checks without modifying the frontend dependency.

## 2. Integration evidence

- [x] 2.1 Run `openspec validate nexum-sse-checkpoint-concurrency --strict`, record the result, and verify the task checklist, implementation diff, tests, and design/spec artifacts agree.
- [x] 2.2 Run the available local Spring/Runtime availability check and attempt the SSE smoke when the patched pair is available; evidence is `Spring /actuator/health=UP` and Runtime unauthenticated access returns the expected `401 NEXUM_AUTH_REQUIRED`. The active Java process is the original checkout, not this patched worktree, so patched repeated-reconnect log verification remains an explicit post-restart deployment check rather than being claimed here.

## Workflow follow-up

- Archive the completed OpenSpec change after all implementation and review gates pass.
- Merge the verified task branch into the confirmed `develop` integration branch and pass the worktree closure gate.
