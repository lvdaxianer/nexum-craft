# Tasks

## 1. Backend recent target query

- [x] 1.1 Add bounded optional `recentKeys` and `recentItems` support to `GET /api/v1/session-monitors` with ownership-scoped repository `IN` queries, deduplicated single batch aggregation, cache-key isolation, over-limit `400` rejection and backward-compatible constructors, update `apis/session-management.md`, and pass focused Maven tests plus `openspec validate session-mini-card-active-recent-groups --strict`

## 2. Frontend recent tracking and dual groups

- [ ] 2.1 Add per-user localStorage recent-opened tracking, pass top 5 recent keys through monitor store/api polling, add pure 5+5 deduplicated group selector, render two labelled groups in `SessionFocusMiniCard.vue` with internal scrollbar and unified item lookup for drawer open, record opens from drawer and full-page routes in `SessionFocusDock.vue`, update i18n, mock handler, unit tests and `session-focus-dock` Playwright E2E, and pass full frontend unit tests, typecheck and build

## Workflow follow-up

- Complete per-task `code-review-spec` audits, atomic commits and sequential merges into `develop`.
- Run cross-package final verification and archive this OpenSpec change with the CLI, merging the archive branch back to `develop`.
