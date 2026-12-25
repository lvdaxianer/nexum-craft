# Tasks

## 1. Bridge 模型目录访问恢复

- [x] 1.1 在工作区、快速会话和交付 Nexum bridge 中集中维护模型目录只读白名单，并补充模型目录转发、Session 模型更新边界和非法路径拒绝测试；验证命令：`mvn -q -Dtest='*NexumBridgeServiceTest' test`。

### Task boundary and dispatch plan

- Module-oriented agent name: Nexum Bridge Reliability Agent
- Owned responsibility: `backend/src/main/java/com/nexumcraft/platform/common/nexum/NexumRuntimePathPolicy.java`、三个 bridge service 及对应 bridge 单元测试；确保 ChatSurface 模型目录和 Session 模型绑定请求通过现有授权边界。
- Allowed files/modules: 公共 Runtime 路径策略、上述三个 bridge service、对应 `backend/src/test/java` bridge 测试、当前 OpenSpec change 目录。
- Out of scope: 前端自制模型选择器、`nexum-ai` 依赖升级、Runtime 协议改造、模型管理 API、数据库迁移、权限策略实现。
- Dependencies: `nexum-ai@1.1.2` 的 `loadModelPools` 使用 `/api/nexum/providers` 并回退 `/api/experimental/nexum/models`；Session 模型更新继续使用现有 `/api/nexum/session/{id}/models` 路径。
- Focused verification: `mvn -q -Dtest='*NexumBridgeServiceTest' test`。
- Broader verification: `mvn -q test`、`npm --prefix frontend run test:unit -- --run`、`npm --prefix frontend run build`。
- Handoff evidence: `git diff --check`、focused test output、broader test/build output，以及变更后 bridge 路径白名单和测试覆盖摘要。
- Dispatch decision: shared bridge path policy spans three services, so direct main-agent execution is used instead of parallel implementers; this avoids overlapping edits and keeps one security review boundary.

## Workflow follow-up

- Run OpenSpec validation, plan consistency audit, domain/code review and per-task audit before marking 1.1 complete.
- Commit the task with the required full Chinese Conventional Commit footer, merge it into `develop`, verify ancestry, and remove the clean task worktree.
- Run the final audit and archive `restore-nexum-model-picker` after all task gates pass.
