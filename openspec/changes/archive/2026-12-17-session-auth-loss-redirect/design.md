# Design

## Context

See `proposal.md` for the user-visible problem. The HTTP client already retries a protected request once through the existing refresh handler, and the auth store already clears its in-memory token when refresh fails. The missing boundary is the hand-off from that failure to application navigation; business stores currently only render the raw 401 message.

## Goals / Non-Goals

**Goals:**

- Make authentication loss a single cross-cutting client event.
- Preserve the existing one-refresh retry behavior.
- Ensure explicit unauthenticated requests are not treated as stale authenticated pages.
- Make the browser leave protected UI after the event and offer login recovery.

**Non-Goals:**

- No backend endpoint or token format changes.
- No password storage, password hashing, or transport changes.
- No change to authorization decisions for menus or business APIs.

## Decisions

1. **Notify at the API-client boundary.** The client owns the complete 401 decision tree, so it can distinguish a protected request from `skipAuth` bootstrap traffic and can notify exactly when refresh is unavailable or exhausted. This is preferred over adding 401 handling to every Pinia store, which would leave gaps and duplicate navigation logic.

2. **Keep refresh retry bounded to one attempt.** A request that has already been retried must not start another refresh cycle. If that retry is still 401, the same session-loss notification is emitted and the original error remains available to the caller.

3. **Let the auth store own session cleanup and recovery navigation.** The store installs the client callback, clears the in-memory session, and navigates to the named login route through the existing router. This keeps routing policy out of the transport layer while ensuring all protected pages recover consistently.

4. **Do not notify for `skipAuth` requests.** Login, captcha, public-key, and refresh requests are expected to be unauthenticated; bubbling their 401 into global navigation would create a redirect loop and hide the operation-specific error.

## Risks / Trade-offs

- [Risk] Several concurrent protected requests may observe the same expired session and request navigation more than once → make the auth-store handler idempotent while navigation is already on the login route.
- [Risk] A test transport may not install a router during unit tests → make the callback optional and test the API-client notification independently; the browser app installs the real handler during auth-store initialization.
- [Risk] The failed business operation remains rejected after navigation → preserve the existing error contract so the page can be retried after the user logs in again.

## Migration Plan

No data migration is required. Deploy the frontend change, reload the browser, and re-authenticate once if an old tab still holds an invalid in-memory token. Rollback is limited to reverting the frontend commit.
