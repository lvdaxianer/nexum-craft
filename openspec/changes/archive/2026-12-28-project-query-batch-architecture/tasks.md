# Tasks

## 1. Backend project read boundaries and batch assembly

- [x] 1.1 Add a service-level RED test with multiple visible projects verifying one grouped workspace query, zero list-path detail reads, correct ID mapping, and no association query for an empty page; verified with `cd backend && mvn -Dtest=ProjectManagementServiceTest test`.
- [x] 1.2 Add controller RED contract coverage for `GET /api/v1/projects/summary` and the card-list response shape; verified with `cd backend && mvn -Dtest=ProjectControllerTest test`.
- [x] 1.3 Add card and summary DTOs while keeping the existing full project detail response for `GET /api/v1/projects/{id}`; verified by focused compilation and controller tests.
- [x] 1.4 Add collection-based workspace aggregation and project active/archived count repository methods with platform, visibility, and deleted-row predicates; verified by service interaction tests and Spring context startup.
- [x] 1.5 Refactor list service assembly to page once, aggregate associations once, and map in memory without model/template/repository reads; verified by the service interaction test proving query count does not grow with project count.
- [x] 1.6 Add the independent summary controller endpoint and preserve lazy complete detail semantics; verified by standalone envelope tests and real `ProjectControllerTest` summary coverage.
- [x] 1.7 Update `apis/project-management.md` for list, summary, and detail boundary/request/response/error/curl contracts; verified by route coverage inspection against `ProjectController`.
- [x] 1.8 Run backend verification; focused and integration tests passed, `mvn -DskipTests package` passed, while the unrelated full-suite run exposed pre-existing environment/configuration failures recorded in the task handoff.

## 2. Frontend project cards, summary, and independent states

- [x] 2.1 Add API RED tests for card-list mapping and summary envelope unwrapping; verified with focused API tests.
- [x] 2.2 Add store RED tests for server workspace counts, independent summary state, summary failure isolation, and stale-list response rejection; verified with focused store tests.
- [x] 2.3 Add page RED tests for parallel entry loads, cards-before-summary rendering, summary-only retry, and closed-drawer request absence; verified with focused page/drawer tests.
- [x] 2.4 Implement typed summary API and card-only list mapping while preserving HTTP/mock envelope behavior; verified API tests and mock contract coverage.
- [x] 2.5 Implement independent card/summary store state and current-query stale-response protection; verified store tests and lifecycle refresh behavior.
- [x] 2.6 Update the project page for independent loading/error/retry and preserve URL filtering, pagination, empty, and stale-response behavior; verified page tests.
- [x] 2.7 Make the project card render the server-provided `workspaceCount` and preserve existing navigation/member semantics; verified component/page tests.
- [x] 2.8 Run frontend typecheck, production build, and full unit suite; `vue-tsc --noEmit`, `vite build`, and `npm run test:unit` passed (132 files, 667 tests).

## 3. Platform layout boundary and cross-module verification

- [x] 3.1 Add or strengthen layout integration coverage for one session-monitor lifecycle plus one cards request and one summary request when entering `/projects`; verified by the focused layout/session/project suite.
- [x] 3.2 Apply only the minimal lifecycle fix needed to prevent duplicate layout monitor/project entry requests; verified by the integration assertion that the monitor starts and stops once, with no session-monitor business behavior changes.
- [x] 3.3 Run the combined frontend project/layout suite and verify all listed tests pass; verified with 6 files and 50 tests passing.
- [x] 3.4 Run the broader verification gates; backend `mvn test` passed with 655 tests, frontend `npm run test:unit` passed with 132 files and 669 tests, and frontend typecheck/build passed.
- [x] 3.5 Run `openspec validate project-query-batch-architecture --strict` and `git diff --check`; verified after the final task changes.
- [x] 3.6 Commit the task-scoped changes with the required body/footer and merge them into `develop` after the closeout audit.

## Workflow follow-up

- Perform the canonical development-workflow task markers, code review, task-closeout audit, OpenSpec archive, integration merge into `develop`, worktree cleanup, and final audit after implementation.
