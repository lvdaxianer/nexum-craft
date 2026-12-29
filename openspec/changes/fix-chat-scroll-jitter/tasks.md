# Tasks

## 1. Chat scroll stability

- [x] 1.1 Add the native message-body scroll contract, regression test it RED/GREEN, and verify frontend typecheck, unit tests, production build, and Chromium computed styles.

## Task 1 audit evidence

- Plan consistency: implementation is limited to the approved Chat Surface scroll contract; no backend, protocol, dependency, or unrelated worktree files changed.
- Acceptance: vertical gestures are isolated to the native message body; browser scroll anchoring is delegated to the package's history compensation; transcript items use real layout heights; native follow-tail behavior remains unchanged.
- Focused evidence: RED failed on the missing selectors; GREEN `npm run test:unit -- src/components/chat/AgentChatSurface.spec.ts` passed 7/7.
- Broader evidence: `npm run typecheck` passed; `npm run test:unit -- --no-file-parallelism` passed 140/140 files and 712/712 tests; `npm run build` passed; `openspec validate fix-chat-scroll-jitter --strict` passed.
- Runtime evidence: Chromium mounted the real `nexum-chat` with 80 history messages; after upward scrolling and appending a new message, `scrollTop` stayed unchanged (`delta=0`) and computed styles were `pan-y`, `contain`, `none`, and `visible` as designed.
- `code-review-spec`: passed; new comments are Chinese, imports and variables are used, no API/logging/thread-pool concerns apply, and the diff is scoped and formatted.
- `frontend-interaction-guidelines`: passed; the existing native scroll surface is preserved, touch/mouse scroll chaining is isolated, no new custom component or state-changing action was introduced, and the virtualization trade-off is documented.
- Unfinished tasks: none.

## Task boundary and dispatch

- Module-oriented agent: `chat-scroll-stability`.
- Owned responsibility: preserve stable user-controlled vertical scrolling in the native Chat Surface transcript.
- Allowed files: `frontend/src/components/chat/AgentChatSurface.vue`, `frontend/src/components/chat/AgentChatSurface.spec.ts`, this OpenSpec change, and `docs/superpowers/specs/2026-12-29-fix-chat-scroll-jitter-design.md`.
- Out of scope: third-party package files, dependency upgrades, backend/API changes, session switching, composer behavior, and unrelated dirty-worktree files.
- Dependencies: existing `nexum-ai` 1.3.3 Chat Surface selectors and current `AgentChatSurface` mount contract.
- Focused verification: `npm run test:unit -- src/components/chat/AgentChatSurface.spec.ts`.
- Broader verification: `npm run typecheck`, `npm run test:unit`, and `npm run build` from `frontend/`.
- Handoff evidence: RED failure caused by missing scroll selectors, GREEN focused test, broader command output, review findings, and browser long-transcript verification.

## Workflow follow-up

- Run the plan-implementation audit, `code-review-spec`, frontend interaction review, and per-task audit.
- Mark task 1.1 complete only after all required gates pass, then commit and merge the task branch into `develop`.
- Archive the completed OpenSpec change and verify the final integration branch.
