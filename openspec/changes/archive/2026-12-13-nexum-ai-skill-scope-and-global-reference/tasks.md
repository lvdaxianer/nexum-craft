# Tasks

## 1. Runtime Skill API compatibility

- [x] 1.1 Replace the old Global Skill gateway contract with explicit Global register/unregister operations using `{name,path}` and add request-level tests proving no `address` field or Runtime id dependency remains.
- [x] 1.2 Add Session Skill source types to the Session request boundary, include `sessionSkills` during new-session creation, and add HTTP contract tests for single and batch private Skill payloads.
- [x] 1.3 Update the Runtime error mapping and bounded request logging for Global and Session Skill operations, then run the session/gateway unit tests.

## 2. Template Skill Session provisioning

- [x] 2.1 Change project template provisioning to pass prepared Skill `{name,path}` sources to new or existing Sessions without calling Global register or per-Skill Global enable, and verify with orchestration tests that the Runtime Global gateway is never used.
- [x] 2.2 Preserve retry behavior for existing Sessions by using the batch Session Skill endpoint and verify no-Skill templates make no Skill request.
- [x] 2.3 Update the affected `platform/nexum-runtime-bridge` and `platform/scenario-project-creation` behavior tests/spec references and run the project/session test suites.

## 3. Persistent Global Skill reference domain

- [x] 3.1 Add the `global_referenced` schema migration with a false default for existing resources and update migration coverage for H2/PostgreSQL paths.
- [x] 3.2 Add the domain field, state transition methods, and `SkillResponse.globalReferenced` projection; verify persistence and JSON contract tests cover default, enabled, and cleared states.
- [x] 3.3 Implement secure current-package materialization under the configured Runtime Global Skill root with temporary-directory, path-boundary, and ZIP-entry tests.

## 4. Global reference lifecycle and REST API

- [x] 4.1 Implement the Global reference application service with row locking, `APPROVED + enabled + current` gates, idempotent register/unregister behavior, and Runtime failure rollback semantics; verify service tests for every gate and failure path.
- [x] 4.2 Integrate automatic cancellation before disable, reject, upload/edit, current-version switch, and delete; verify each mutation preserves the invariant that an ineligible Skill cannot remain globally registered.
- [x] 4.3 Add authenticated `POST /api/v1/skills/{id}/global` and `DELETE /api/v1/skills/{id}/global` Controller routes with audit events, stable error codes, and resource-lock validation; verify Controller contract tests for authorization, conflict, success, and Runtime failure.
- [x] 4.4 Update `apis/skill-marketplace.md` with both endpoints, request/response fields, permissions, error codes, idempotency, and runnable curl examples; verify the documented routes match Controller mappings.

## 5. Skill Marketplace UI

- [x] 5.1 Add `globalReferenced` to frontend types and implement reference/cancel API requests plus Pinia actions using the existing per-Skill pending-action guard; verify API and store tests.
- [x] 5.2 Add conditional “引用全局/取消全局” card actions, confirmation for cancellation, loading/disabled states, and safe error messaging; verify page tests cover eligible, ineligible, referenced, and failed actions.
- [x] 5.3 Update the marketplace explanatory copy and status presentation so Runtime Global state is distinct from PUBLIC publication state; verify the rendered card behavior with the existing Vue test suite.

## 6. Integrated verification

- [x] 6.1 Run `openspec validate nexum-ai-skill-scope-and-global-reference --strict` and resolve all specification/task validation findings.
- [x] 6.2 Run backend unit, contract, migration, and integration tests plus frontend typecheck and tests; verify no old `address` registration or template Global registration call remains with repository searches.
- [x] 6.3 Perform the final plan/spec implementation audit, apply `code-review-spec`, run the project hygiene/secret scan, and record the evidence before merging the task branch into `develop`.

## Workflow follow-up

- Archive the completed OpenSpec change after implementation, review, and final verification pass.
- Verify the archived specs and change status after archival.
