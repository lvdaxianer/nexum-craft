# Tasks

## 1. API client session-loss contract

- [x] 1.1 Add a protected-request authentication-loss callback and regression tests proving refresh exhaustion and an unauthorized retry notify exactly once; verify with the focused API client test command.
- [x] 1.2 Verify login, captcha, and refresh requests marked unauthenticated do not invoke the callback; verify with the same focused test suite.

## 2. Browser recovery integration

- [x] 2.1 Install an idempotent auth-store handler that clears stale session state and routes the browser to the login page; verify with auth-store/router tests.
- [x] 2.2 Run frontend typecheck, lint, unit tests, and production build; verify the browser no longer leaves a stale authenticated page after a protected 401.

## Workflow follow-up

- Archive the OpenSpec change after all implementation and review gates pass.
- Merge the task branch into `develop`, verify ancestry, then remove the clean task worktree and local task branch.
