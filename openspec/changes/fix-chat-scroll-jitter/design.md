# Design

## Context

See `proposal.md` for the user-visible problem. The application mounts one `nexum-chat` element through `AgentChatSurface`; the third-party element owns the message scroll state and automatically follows the tail while its internal message stream changes. Its message items also use `content-visibility: auto`, so scrolling older content can materialize items and change the measured stream height. The project must not fork or edit the installed package for this localized interaction fix.

## Goals / Non-Goals

**Goals:**

- Keep the native Chat Surface's message body as the only vertical scroll container.
- Preserve user-controlled upward scrolling while new content or lazy layout changes occur.
- Keep native follow-tail behavior when the user returns to the bottom.
- Apply the behavior to every `AgentChatSurface` consumer, including the main session page and focus drawer.

**Non-Goals:**

- Do not change Runtime history, event, or SSE protocols.
- Do not change session switching, message loading, composer submission, or backend APIs.
- Do not replace the third-party Chat Surface or add a new dependency.

## Decisions

1. **Use a project-level scroll contract in `AgentChatSurface`.** Add scoped deep rules for the native message body: vertical touch panning, contained overscroll, and explicit browser scroll-anchor ownership. This keeps scroll gestures inside the chat surface and avoids the page-level scroll chain. A global `body` rule was rejected because it would affect unrelated pages.

2. **Disable virtualization-induced height reflow for chat transcript items.** Override the package's `content-visibility: auto` for `.nexum-chat-item` inside this component, which also makes its intrinsic-size estimate inapplicable. The transcript is already bounded by the scroll container, and stable real heights are more important here than speculative off-screen rendering. Editing `node_modules` or upgrading the package was rejected because it would be hard to reproduce and would widen the release scope.

3. **Keep the package's follow-tail state as the source of truth.** The app will not duplicate or monkey-patch the internal follow-tail state. The fix removes the two layout/gesture conditions that can make the package misclassify the user's scroll; its existing near-bottom behavior remains responsible for resuming tail following.

4. **Verify the contract at the component boundary.** Add a focused source-level regression assertion for the required deep selectors and use the existing component mount test to ensure the native element remains mounted. Browser verification will exercise a long transcript while idle, streaming, and loading earlier history.

## Risks / Trade-offs

- [Risk] Disabling message virtualization can increase layout work for very long transcripts. → Mitigation: keep the change scoped to the chat transcript, run the existing build/type checks, and verify a long-message browser case.
- [Risk] Contained overscroll may change trackpad boundary behavior. → Mitigation: only apply it to the native message body; reaching the bottom still preserves normal follow-tail behavior.
- [Risk] The third-party package may change selector names in a future upgrade. → Mitigation: keep selectors centralized in `AgentChatSurface` and let the focused regression test fail loudly on removal.

## Migration Plan

No data or API migration is required. Deploy the frontend change normally; rollback is a single revert of the component style and regression test if browser verification exposes a package-specific incompatibility.
