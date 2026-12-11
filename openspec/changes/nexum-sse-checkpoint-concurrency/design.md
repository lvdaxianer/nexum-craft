# Design

## Context

See `proposal.md` for the user-visible failure and capability delta. The current bridge forwards Runtime SSE bytes while parsing `data:` lines. Sequence persistence currently performs a JPA entity read-modify-save against a versioned `SessionBinding`, which is unsafe when reconnecting streams update the same binding concurrently. The response headers are flushed before the event loop starts, so failures after that point cannot use the normal JSON error envelope.

## Goals / Non-Goals

**Goals:**

- Make event-sequence checkpoint persistence monotonic and safe under concurrent or duplicate updates.
- Keep checkpoint persistence out of the critical path that forwards already-established SSE bytes.
- Preserve tenant/workspace authorization and the existing `afterSequence` recovery contract.
- Make the failure behavior testable without requiring a live Nexum Runtime.

**Non-Goals:**

- Do not change the Nexum Runtime protocol, frontend adapter, or `nexum-ai` dependency.
- Do not add a database migration; the existing sequence and version columns are sufficient.
- Do not redesign general-purpose exception handling for non-streaming endpoints.

## Decisions

### 1. Use a conditional atomic repository update

Add a repository operation scoped by `platformId` and `workspaceId` that updates `lastEventSequence` only when the incoming sequence is greater than the stored value. The update also increments the JPA version value so later entity state transitions continue to observe the version boundary. A lower or equal sequence is an idempotent no-op.

This is preferred over a read-modify-save retry loop because a reconnect storm should not create a write hotspot that repeatedly reloads and retries the same entity. It is also preferred over writing only at stream close because a disconnect before close would lose the latest recovery cursor.

### 2. Keep the authorization check in the service boundary

`SessionBindingService.recordEventSequence` continues to require an active workspace and uses the platform/workspace-scoped repository update. The bridge remains responsible for validating the requested Session ID before forwarding Runtime traffic. The checkpoint update cannot cross platform or workspace boundaries because those identifiers remain required inputs to the conditional update.

### 3. Treat checkpoint persistence as recoverable side state

The bridge writes Runtime bytes to the servlet output before checkpoint bookkeeping. Checkpoint exceptions are caught around the bookkeeping operation, logged with safe platform/workspace/session context, and do not abort the event loop. The next event or a later reconnect can advance the cursor again; the client also carries its last received sequence.

### 4. Respect committed SSE response boundaries

If the downstream stream or client disconnects after `flushBuffer`, the bridge closes the stream and does not throw a normal API exception that would invoke the JSON `@RestControllerAdvice`. Before the response is committed, existing upstream connection failures still use the stable Runtime-unavailable error contract.

### 5. Verify both persistence and transport behavior

The service/repository test covers duplicate and out-of-order sequences. The bridge test injects a checkpoint failure after an SSE payload has been written and asserts the payload remains available and the bridge does not propagate the persistence exception. Existing authorization and SSE content-type tests remain unchanged.

## Risks / Trade-offs

- [Risk] A temporary database failure can leave the persisted cursor behind the last delivered event. → The stream remains usable, and the client reconnects with its last observed cursor; the conditional update is retried by later events without losing Runtime history.
- [Risk] A bulk/conditional update bypasses the managed entity dirty-check path. → The operation updates the version column explicitly and does not reuse a stale managed entity in the same transaction; entity state transitions continue to use the version field.
- [Risk] Ignoring a checkpoint exception could hide a persistent database outage. → Emit a WARN with request trace and scoped identifiers, while preserving the existing request audit logs and avoiding tokens or payload data.

## Migration Plan

No schema migration is required. Deploy the repository/service/bridge change together, run the focused persistence and bridge tests, then run the broader backend and frontend checks. Rollback is a code rollback; the existing `last_event_sequence` and version columns remain compatible with the previous implementation.
