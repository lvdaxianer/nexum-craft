# Tasks

## 1. Domain and storage foundation

- [x] 1.1 Add scenario keys, code-source metadata, provisioning status/checkpoint, and session-binding records with platform-scoped persistence; verify repository tests cover create, reload, and idempotency uniqueness.
- [x] 1.2 Add root/path boundary validation and directory layout services for `<root>/<projectId>/<workspaceId>/references`, optional `git`, and `artifacts`; verify traversal, empty-root, unwritable-root, and repeat-initialization tests fail before implementation and pass afterward.
- [x] 1.3 Add the project initialization request/result/error contract, including idempotency key, recovery checkpoint, session entrypoint, and model snapshot; verify controller contract tests assert safe error bodies and no Runtime credentials.
- [x] 1.4 Add real platform settings read/write APIs; validate and prepare the configured root before persistence, update runtime configuration only after success, and restore the persisted root after restart.

## 2. Provisioning and session binding

- [x] 2.1 Implement the idempotent project provisioning Saga with durable checkpoints, retry, and safe compensation; verify QA and DELIVERY initialization tests create exactly one project, workspace, references directory, and session binding.
- [x] 2.2 Implement the platform-side Nexum session binding adapter and get-or-create policy; verify QA reopens one long-lived session and DELIVERY binds one session per Delivery Round while all stages share it.
- [x] 2.3 Add recovery reads for refresh, reconnect, and Runtime restart, including last event position and persisted model configuration snapshot; verify recovery tests return a resumable state without creating duplicate sessions.

## 3. Scenario creation experience

- [x] 3.1 Refactor the new-project page into scenario-first steps with QA and DELIVERY resource differences, mandatory text/multimodal models, and the “创建项目并进入会话” action; verify component tests cover disabled states and submitted payloads.
- [x] 3.2 Add initialization progress, failure checkpoint, retry, and direct session navigation states; verify page tests retain form state after failure and navigate only after `READY`.
- [x] 3.3 Update project/workspace entry points to display scenario and open the server-provided session route; verify refresh and empty/error states use API responses without fixture fallback.

## 4. Integration verification and documentation

- [x] 4.1 Add API documentation for provisioning, root status, session binding, idempotency, and recovery error codes; verify the documented examples match controller tests.
- [x] 4.2 Run backend tests, frontend typecheck/unit/build, OpenSpec validation, project-hygiene checks, and a smoke test against a configured root; record failures and recovery behavior in the change notes.

## Workflow follow-up

- Nexum Runtime message/SSE/cancel/retry behavior is consumed through the beta4 protocol and the platform-controlled bridge; the platform persists the business binding, model snapshot, archive state, and event cursor.
- The platform intentionally does not implement multiplayer same-file editing.
- Archive the OpenSpec change after implementation, review, verification, and task audit pass.
