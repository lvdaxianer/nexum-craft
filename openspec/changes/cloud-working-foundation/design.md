# Design

## Context

See `proposal.md` and the product design set in `docs/product/`. The current backend persists projects and workspaces separately, while the frontend presents source types before it expresses the user's actual scenario. Existing workspace creation also derives paths from the old workspace-root convention rather than the required platform-root/project/workspace boundary. Nexum-AI Runtime is an external integration boundary; this change must not implement or fork Runtime internals.

## Goals / Non-Goals

**Goals:**

- Make platform root validation a server-enforced prerequisite for project creation.
- Model the first slice of scenario-driven creation for QA and DELIVERY.
- Make project creation an idempotent provisioning Saga that returns a session entrypoint.
- Persist the business-to-Nexum session binding and enough state to recover it.
- Keep references, optional git content, and generated artifacts physically separate.
- Preserve backward compatibility for existing project source fields while adding scenario semantics.

**Non-Goals:**

- Changing Nexum-AI Runtime's session, event, execution, or SSE implementation.
- Real-time multi-user editing or same-file collaboration.
- Implementing all post-MVP scenarios, full delivery stage automation, deployment adapters, or reconciliation jobs in this first change.
- Exposing Runtime admin credentials to the browser.

## Decisions

### 1. Use an explicit provisioning record and checkpoint state

Project creation is represented by a durable provisioning record keyed by platform and idempotency key. Checkpoints are ordered as `VALIDATING`, `PROJECT_CREATED`, `WORKSPACE_CREATED`, `REFERENCES_READY`, `SOURCE_READY`, `SESSION_BOUND`, `READY`, with `FAILED` carrying the failed checkpoint and a safe recovery action. A retry reads the record and resumes the first incomplete checkpoint.

Alternative considered: create all rows and directories inside one HTTP request without a record. Rejected because file system and Runtime effects cannot share the database transaction and would leave opaque partial state after a disconnect.

### 2. Centralize path derivation in a boundary service

All paths are resolved from the configured platform root and opaque IDs, then checked with normalized absolute paths before any I/O. The service owns `projectId/workspaceId/references`, optional `git`, and `artifacts`; callers never provide a free-form physical path for a created resource.

Alternative considered: keep accepting workspace paths from the browser. Rejected because it permits path escape and couples the UI to host storage.

### 3. Keep scenario templates separate from source type

`scenarioKey` selects the pipeline and session policy. DELIVERY retains the existing Git/FOLDER/BLANK source choices as a nested source configuration; QA has no code source. This allows later templates without turning `ProjectType` into an unbounded enum.

Alternative considered: add `QA` to the existing project type enum. Rejected because source type and working scenario have different responsibilities and future scenarios need different resource composition.

### 4. Use a platform-side session binding adapter

The platform stores the business binding and calls a narrow adapter for session creation/get-or-create. The adapter receives a model snapshot and workspace boundary, returns a session reference and recovery metadata, and is the only server-side boundary allowed to hold Runtime connection details. Beta4 compatibility is verified through the adapter contract; Runtime code remains owned by the Nexum-AI workstream.

Alternative considered: let the frontend call Runtime directly. Rejected because it breaks authorization, persistence, and recovery guarantees.

### 5. Return a creation result that is also a navigation contract

The create endpoint returns project, workspace, session, provisioning state, and a stable session route. The frontend treats `READY` as a redirect instruction and treats `FAILED`/in-progress as a resumable initialization screen. This avoids a transient blank project detail page.

## Risks / Trade-offs

- [Runtime beta4 contract drift] → Keep the adapter typed and contract-tested; do not couple domain services to Runtime implementation classes.
- [File system failure after database commit] → Persist checkpoints, use temp directories plus atomic rename where possible, mark `FAILED`, and make retry/compensation explicit.
- [Existing projects use old paths] → Read old records without rewriting them in this change; new provisioning uses the new boundary and a migration task remains explicit.
- [Large scope across frontend and backend] → Implement in task groups with RED/GREEN tests and keep the first release limited to creation, binding, and recovery contracts.

## Migration Plan

1. Deploy schema additions and server-side validation without changing existing read routes.
2. Enable the new scenario wizard and provisioning endpoint behind the existing create entry.
3. Verify new projects use the new directory boundary and existing projects remain readable.
4. Roll back by disabling the new create route; retain provisioning records for retry after redeploy.

## Open Questions

None. Beta4 Runtime details are intentionally isolated behind the adapter and can be finalized by the Nexum-AI workstream without changing the platform behavior contract.
