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

- [ ] 2.1 Add API RED tests for card-list mapping and summary envelope unwrapping; verify with `cd frontend && npm run test:unit -- src/modules/project/api.spec.ts`.
- [ ] 2.2 Add store RED tests for server workspace counts, independent summary state, summary failure isolation, and stale-list response rejection; verify with `cd frontend && npm run test:unit -- src/modules/project/stores/project.store.spec.ts`.
- [ ] 2.3 Add page RED tests for parallel entry loads, cards-before-summary rendering, summary-only retry, and closed-drawer request absence; verify with focused project page/drawer tests.
- [ ] 2.4 Implement typed summary API and card-only list mapping while preserving HTTP/mock envelope behavior; verify API tests pass.
- [ ] 2.5 Implement independent card/summary store state and current-query stale-response protection; verify store tests pass.
- [ ] 2.6 Update the project page for independent loading/error/retry and preserve URL filtering, pagination, empty, and stale-response behavior; verify page tests pass.
- [ ] 2.7 Make the project card render the server-provided `workspaceCount` and preserve existing navigation/member semantics; verify component/page tests pass.
- [ ] 2.8 Run `cd frontend && npm run typecheck && npm run build`; record clean type/build output before committing the frontend task.

## 3. Platform layout boundary and cross-module verification

- [ ] 3.1 Add or strengthen layout integration coverage for one session-monitor lifecycle plus one cards request and one summary request when entering `/projects`; verify focused layout/session/project tests.
- [ ] 3.2 Apply only the minimal lifecycle fix needed to prevent duplicate layout monitor/project entry requests; verify no session-monitor business behavior changes.
- [ ] 3.3 Run the combined frontend project/layout suite and verify all listed tests pass.
- [ ] 3.4 Run `cd backend && ./mvnw test` and `cd ../frontend && npm run test:unit && npm run typecheck && npm run build`; verify all broader gates pass.
- [ ] 3.5 Run `openspec validate project-query-batch-architecture --strict` and `git diff --check`; verify strict validation and whitespace checks pass.

## Workflow follow-up

- Perform the canonical development-workflow task markers, code review, task-closeout audit, OpenSpec archive, integration merge into `develop`, worktree cleanup, and final audit after implementation.
