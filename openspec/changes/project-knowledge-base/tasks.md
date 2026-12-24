# Tasks

## 1. Project material backend

- [x] 1.1 **Module-oriented boundary: project-material backend**. Own `backend/src/main/java/com/nexumcraft/platform/project/material/**`, project material migrations, focused service/controller/repository tests, and `apis/project-materials.md`; out of scope are frontend files and Runtime tool wiring; dependency is the existing project visibility service; verify with focused Maven tests for create, update, conflict, lifecycle, pagination, search and cross-project access; handoff evidence is the passing test output plus API document.
- [x] 1.2 Add project material, version, group and tag persistence with safe migrations and stable lifecycle/version fields; verify Flyway migration and repository tests run against the existing H2 test profile.
- [ ] 1.3 Implement authenticated project-scoped CRUD, group/tag updates, deprecate/restore, pagination and text search with stable error responses and optimistic version checks; verify controller/service tests cover success, validation, duplicate title, stale version and unauthorized project access.
- [ ] 1.4 Add Markdown/text upload parsing for supported small text files and document every affected public route in `apis/project-materials.md`; verify upload success, unsupported type, size limit and retry-safe duplicate request behavior.

## 2. Project material frontend

- [ ] 2.1 **Module-oriented boundary: project-material frontend**. Own `frontend/src/modules/project-material/**`, project routes, project entry links, mock handlers/fixtures and related i18n; out of scope are backend domain files and Runtime bridge code; dependency is the backend API contract from task 1; verify focused Vitest tests and `npm run typecheck`; handoff evidence is the page/component test output and a route smoke check.
- [ ] 2.2 Add project material API/store types and a project-card/detail entry that preserves project ID in the route; verify route and store tests keep project context and handle empty, loading, error and permission states.
- [ ] 2.3 Build the material library list with group/tag filters, active/deprecated filter, paginated search, rename, deprecate/restore, upload and same-name conflict recovery; verify interaction tests cover pending state, repeated clicks, failed retry, delete-free recovery and stale search response handling.
- [ ] 2.4 Build the Markdown editor with title editing, group/tag metadata, autosave status, manual retry and edit/preview split mode using the existing editor conventions; verify preview tests cover headings, lists, blockquotes, code and links, and save tests preserve drafts on failure.

## 3. AI project material access

- [ ] 3.1 **Module-oriented boundary: project-material AI access**. Own the project material search/read application service and the Runtime bridge/tool adapter plus focused tests; out of scope are editor UI and file storage internals; dependency is task 1's project-scoped service; verify tool tests reject cross-project, deprecated and AI-disabled reads and return source metadata for valid reads.
- [ ] 3.2 Expose controlled project material search and read operations for workspace sessions, including query, group/tag filters, bounded results, snippet/source metadata and normal-status authorization; verify integration tests cover valid search/read and forbidden access.

## 4. Integration verification

- [ ] 4.1 Run backend focused and broader test suites, frontend unit/typecheck/build suites, OpenSpec validation, API documentation coverage and a project material route smoke test; verify all acceptance scenarios have evidence and no unrelated files are changed.

## Workflow follow-up

- Archive the completed OpenSpec change after all tasks, audits and integration checks pass.
- Return to `develop`, verify the merged task ancestry, clean source checkout and removed task worktrees.
