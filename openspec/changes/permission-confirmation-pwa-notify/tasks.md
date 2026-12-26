# Tasks

## 1. Notification scheduler, delivery and permission gateway

- [x] 1.1 Implement pure debounce/min-interval/max-wait permission notification scheduler with request dedupe and reconcile/dismiss semantics, `sendPwaSystemNotification` in `utils/system-notify.ts` (page Notification with click callback first, Service Worker `showNotification` fallback, fixed tag and existing switch enforcement), permission pending query gateway with bounded timeout and envelope normalization, content formatter with i18n keys, native `replyPermission` bridge URL contract test, and focused unit tests passing

## 2. SSE hub hook, hidden compensation and drawer navigation

- [ ] 2.1 Wire `onSessionEvent` into `progress-hub.ts` ingest without changing SSE budget, connect permission notification controller via `progress-hub-runtime.ts` and `SessionFocusDock.vue` (hidden-only bounded-concurrency compensation of `GET /permission`, visibilitychange handling, click-to-open drawer via `focusSession` or focus existing full-page chat), add controller and hub hook unit tests plus Playwright E2E for multi-session hidden debounce aggregation into one notification and click opening drawer, and pass full frontend unit tests, typecheck and build

## Workflow follow-up

- Complete per-task `code-review-spec` audits, atomic commits and sequential merges into `develop`.
- Run final cross-package verification and archive this OpenSpec change with CLI, merging archive branch to `develop`.
