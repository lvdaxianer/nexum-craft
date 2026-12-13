# Tasks

## 1. Branch-aware source preparation

- [x] 1.1 **模块边界：项目创建、工作区 Fork、会话来源准备；责任代理：主代理直接执行。** 允许修改 `frontend/src/modules/project/**`、`frontend/src/modules/workspace/**`、`frontend/src/modules/session/**`、`frontend/src/mock/handlers/core.handlers.ts`、对应前端测试、`backend/src/main/java/com/nexumcraft/platform/project/**`、`backend/src/main/java/com/nexumcraft/platform/workspace/**`、`backend/src/main/java/com/nexumcraft/platform/session/**`、`apis/project-management.md`、`apis/workspace-management.md` 和本 change 资产；禁止修改 Runtime 内部、Git 凭据系统、无关项目资料和依赖版本。依赖：现有项目/工作区/会话 API 与受控终端能力。采用直接执行 fallback：任务横跨共享 DTO、Mock、UI 和 Runtime 会话初始化，无法安全拆成不重叠的实现 worktree。先用 TDD 为 Git/非 Git 条件、分支列表过滤与降级、Fork 分支提交、初始会话消息写 RED 测试，再实现最小 GREEN 逻辑；聚焦验证为 `npm run test:unit --prefix frontend -- src/modules/project/pages/ProjectCreatePage.spec.ts src/modules/workspace/components/WorkspaceCloneDialog.spec.ts src/modules/session/source-preparation.spec.ts` 与 `mvn -q -f backend/pom.xml -Dtest=WorkspaceControllerTest,ProjectControllerTest test`；更广验证为 `npm run typecheck --prefix frontend`、`npm run test:unit --prefix frontend`、`npm run build --prefix frontend`、`mvn -q -f backend/pom.xml test`、`openspec validate branch-aware-session-fork --strict`、`git diff --check`。REST 文档覆盖 `WorkspaceController` 与 `ProjectController` 对应工作区/项目端点，以及会话初始化消息行为。交付证据：分支查询端点、类型条件 UI、一次性会话初始消息、真实/Mock 契约、前后端测试、API 文档和上述命令输出。

## Workflow follow-up

- 任务通过 RED/GREEN、broader verification、计划一致性审计、`code-review-spec`、前端/后端领域审查、REST API 文档门禁、per-task audit 和项目卫生检查后，标记本任务完成并提交一个带 OpenSpec footer 的原子 commit。
- 将任务分支合并回 `develop`，通过 worktree closure gate 后归档 `branch-aware-session-fork`，最后在 `develop` 上验证集成状态。
