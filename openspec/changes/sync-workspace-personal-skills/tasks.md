# Tasks

## 1. End-to-end workspace personal Skill synchronization

- [x] 1.1 Implement the workspace personal Skill sync contract across persistence, backend service/controller, frontend session lifecycle, and API documentation; add focused backend and frontend tests that cover fingerprint short-circuiting, empty-library cleanup, Runtime failure recovery, authorization, sync-before-chat mounting, retry, and stale workspace responses; verify with the focused Maven/Vitest tests, frontend typecheck, backend package tests, and `openspec validate sync-workspace-personal-skills --strict`.

### Task boundary and dispatch plan

- Module agent: `workspace-personal-skill-sync` (主 agent 直接执行；回退理由：后端聚合根、公共接口和前端会话生命周期共享同一同步契约，拆分实现会产生高耦合接口漂移风险)。
- Owned responsibility: `backend/src/main/java/com/nexumcraft/platform/session`, `backend/src/main/resources/db/migration`, `backend/src/test/java/com/nexumcraft/platform/session`, `frontend/src/modules/session`, `frontend/src/i18n`（仅复用现有文案时不改 i18n），以及 `apis/session-management.md`。
- Out of scope: Skill 广场资源管理、全局 Skill 引用、Runtime 协议实现、项目模板 Skill 注册、无关页面和依赖升级。
- Dependencies: 现有个人 Skill 库/指纹服务/物化器、`NexumSkillGateway`、工作区路径边界、平台认证与访问策略。
- Focused verification: `cd backend && mvn -q -Dtest=PersonalSkillSessionSyncServiceTest,WorkspacePersonalSkillSyncServiceTest,SessionBindingControllerContractTest test`; `cd frontend && npm run test:unit -- src/modules/session/pages/SessionWorkbenchPage.spec.ts`。
- Broader verification: `cd frontend && npm run typecheck && npm run test:unit`; `cd backend && mvn test -q`; `openspec validate sync-workspace-personal-skills --strict`。
- Handoff evidence: RED/GREEN 输出、变更文件清单、API 文档覆盖、计划一致性审计和 code-review-spec 审查结果。

## Workflow follow-up

- Run the plan-implementation consistency audit, domain reviews, per-task audit, and secret/artifact check.
- Mark task 1.1 complete only after all required gates pass, then commit and merge the task branch into `develop`.
- Run final OpenSpec verification and archive the completed change after integration.
