# Custom Project Optional Prompt Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. The implementation is tracked as one atomic OpenSpec task because the database, API, UI, and session snapshot behavior must change together.

**Goal:** 允许不使用场景模板的 CUSTOM 项目在使用 Git 时省略 Prompt，并安全地完成项目、工作区和会话初始化。

**Architecture:** 保持模板模式与自定义模式的边界：模板模式继续要求有效场景模板及其内置 Prompt；自定义模式允许零个或一个 Prompt、零个或多个 Skill。后端以可空的项目能力快照表达 Prompt-less 或 Skill-only 组合；会话层继续由内置 Prompt 渲染器提供基础规则，前端只放宽自定义模式的提交条件。

**Tech Stack:** Vue 3、TypeScript、Element Plus、Vitest、Spring Boot、Java、JPA、Flyway、PostgreSQL、OpenSpec。

### Task 1: 实现并验证可选 Prompt 的跨层链路

**Files:**
- Create: `backend/src/main/resources/db/migration/V50__optional_project_prompt_snapshot.sql`
- Create: `backend/src/test/java/com/nexumcraft/platform/project/domain/ProjectTemplateSnapshotTest.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectTemplateSnapshot.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectTemplateSnapshotService.java`
- Modify: `backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java`
- Modify: `backend/src/test/java/com/nexumcraft/platform/identity/IdentityOrganizationMigrationTest.java`
- Modify: `frontend/src/modules/project/pages/ProjectCreatePage.vue`
- Modify: `frontend/src/modules/project/components/ProjectCapabilityPicker.vue`
- Modify: `frontend/src/modules/project/pages/ProjectCreatePage.spec.ts`
- Modify: `frontend/src/i18n/zh.ts`
- Modify: `frontend/src/i18n/en.ts`
- Modify: `apis/project-management.md`
- Create: `openspec/changes/custom-project-optional-prompt/`

**Implementation steps:**

- [x] 先补充后端实体、Controller 与前端页面的失败测试，确认当前失败点分别是 `PROJECT_PROMPT_REQUIRED`、快照拒绝 null Prompt、以及页面提交按钮仍禁用。
- [x] 增加 V50 数据库迁移，使 Prompt 快照字段可空；允许全空 Prompt 快照和 Skill-only 快照，并保留非空 Prompt 的审核、启用、公开校验。
- [x] 让自定义组合只在选择 Prompt 时读取和校验 Prompt；无 Prompt 且无 Skill 时不创建能力快照；项目绑定和会话链路在 Prompt 为空时继续使用平台内置工作区规则。
- [x] 在自定义模式将 Prompt 标为可选，并允许 `CUSTOM + Git + 无 Prompt` 提交；通过显式能力模式事件保留模板模式的场景模板必选约束。
- [x] 同步 API 文档与 OpenSpec delta，并执行定向前后端测试、前端全量测试、类型检查、后端全量测试、OpenSpec 严格校验和 diff 检查。

**Verification commands:**

- `cd frontend && npm run test:unit -- --run src/modules/project/components/ProjectCapabilityPicker.spec.ts src/modules/project/pages/ProjectCreatePage.spec.ts`
- `cd frontend && npm run typecheck && npm run test:unit -- --run`
- `cd backend && mvn -q -Dtest=ProjectControllerTest,ProjectTemplateSnapshotTest test`
- `cd backend && mvn -q test`
- `openspec validate custom-project-optional-prompt --strict`
