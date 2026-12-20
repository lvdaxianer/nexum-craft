# Design

## Context

See `proposal.md` for the motivation. The existing personal upload path already
delegates ZIP inspection, batch atomicity, storage, versioning, and immediate
approval to the same service path used by marketplace uploads. The remaining
contract mismatch is at the service/controller boundary: the personal method
narrows the batch to its first resource and the controller audits and returns
only that resource.

## Goals / Non-Goals

**Goals:**

- Preserve the existing shared package validation and transactional storage path.
- Return every resource produced by a valid personal upload in the existing
  `SkillUploadResponse` list shape.
- Record one successful audit event per returned personal resource.
- Keep personal resources immediately approved and usable, without changing
  marketplace review behavior.

**Non-Goals:**

- No changes to ZIP parsing rules, storage layout, fingerprint calculation,
  session synchronization, or marketplace approval policy.
- No new endpoint or response envelope.

## Decisions

1. **Keep the shared batch implementation as the source of truth.** Change the
   personal service method to return the complete result of `uploadBatch` rather
   than reimplementing package inspection or creating a second upload flow. This
   avoids divergence; changing `uploadBatch` itself is unnecessary.

2. **Audit and serialize the result list at the controller boundary.** The
   controller will iterate over all saved resources for the existing audit event
   and map all resources to `SkillResponse`. This preserves the current HTTP
   envelope and makes the batch behavior observable to API clients.

3. **Test at both service and HTTP contract levels.** A service test proves no
   result is dropped from the batch; a controller contract test proves the JSON
   list and per-resource audit calls. This is preferred over only testing the
   internal list because the regression occurred at both boundaries.

4. **Document the batch response explicitly.** Update the existing Skill API
   documentation to state that personal uploads return all parsed resources,
   while the public upload remains pending and review-gated.

## Risks / Trade-offs

- [Risk] Existing callers may have assumed a single personal resource → The
  endpoint already exposes `data.skills` and the frontend normalizes list
  responses; add contract coverage and retain the list envelope.
- [Risk] A future caller may add side effects outside the list loop → Keep the
  service result immutable for the request and audit only after the batch
  transaction succeeds.

## Migration Plan

1. Deploy the backend service/controller change and its tests.
2. Existing personal resources require no migration; the next upload returns the
   complete batch result.
3. Roll back the application revision if needed; no schema or stored-object
   migration is introduced.
