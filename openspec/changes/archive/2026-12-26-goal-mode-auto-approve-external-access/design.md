# Design

## Context

See `proposal.md` for the motivation and `specs/platform/nexum-runtime-bridge/spec.md` for the observable behavior. Nexum Core's built-in Broker checks `isGoalMode` only for requests that do not require explicit consent, so external-resource requests still become pending interactions.

## Goals / Non-Goals

**Goals:**

- Make the persisted Session `goalMode` flag the authority for automatic permission approval.
- Preserve explicit `deny` policy precedence and the existing non-goal-mode Broker behavior.
- Keep the change local to Runtime composition and cover the decision matrix with focused tests.

**Non-Goals:**

- Do not patch or fork the ignored `nexum-ai` package.
- Do not alter the frontend toggle, permission policy HTTP contract, or tool-level path/host validation.
- Do not remove permission policy storage or pending-interaction APIs.

## Decisions

### Decision: Wrap the existing Broker at the Runtime composition boundary

Create a small adapter that reads the current Session's `goalMode`, delegates non-goal requests immediately, and evaluates the original policy for goal-mode requests to preserve explicit `deny` before returning `allow`. The Core Broker retains existing allow/ask/pending/reply behavior for non-goal requests.

The alternatives were changing `nexum-ai` inside `node_modules` (not reproducible and lost on install) or writing a second complete Broker (duplicates pending, reply, cancellation, and interaction persistence logic). The composition wrapper changes only the missing decision branch.

### Decision: Read Goal Mode from the persisted Session Store

The adapter queries the same `sessionStore` used by the Runtime, so the decision is based on durable Session state and applies consistently after restart. A missing Session or missing `goalMode` is treated as non-goal mode and falls back to the existing Broker.

### Decision: Keep hard execution safeguards below the permission layer

The adapter only returns the permission effect. Tool classification, resource validation, authentication, timeout, and tool execution remain in Nexum Core and the existing tool ports.

## Risks / Trade-offs

- [Risk] A goal-mode user can approve an external-resource request without an interactive pause. → Mitigation: preserve explicit deny policy precedence and keep all lower-level tool validation and execution limits unchanged.
- [Risk] Goal-mode requests add one Session read and one policy read before being auto-allowed. → Mitigation: non-goal requests delegate immediately; the stores are already local Runtime persistence boundaries, so no new remote call or write is introduced.
- [Risk] A stale Session record could make the decision non-goal mode. → Mitigation: fail closed to the existing permission Broker rather than auto-allowing.

## Migration Plan

No data migration is required. Deploy the Runtime with the adapter; existing policy records and Sessions remain compatible. Rollback is the previous Runtime build, which restores the prior goal-mode approval behavior without changing persisted data.

## Open Questions

None.
