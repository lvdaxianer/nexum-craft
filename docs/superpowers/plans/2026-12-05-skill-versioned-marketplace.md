# Skill Versioned Marketplace Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 Skill 广场从覆盖式资源改造成可审核、可切换、可精确下载的不可变版本集合，使已复制到独立会话的旧版本不受后续上传影响。

**Architecture:** `SkillResource` 继续代表逻辑 Skill 与当前版本投影；新增 `SkillResourceVersion` 保存每个 ZIP 版本的独立对象 Key、摘要和审核结果。上传只插入新版本，审核只改变版本，显式切换才更新逻辑资源当前投影；兼容下载路由继续返回当前版本。

**Tech Stack:** Java 21、Spring Boot、Spring Data JPA、Flyway、H2 测试库、Dinghai 文件存储、Vue 3、Pinia、Element Plus、Vitest、TypeScript。

---

## 文件映射

- 后端实体与仓储：`backend/src/main/java/com/nexumcraft/platform/skill/domain/SkillResource.java`、新增 `SkillResourceVersion.java`、对应 Repository/枚举/DTO。
- 后端服务：`backend/src/main/java/com/nexumcraft/platform/skill/service/SkillResourceService.java`、`SkillObjectKeys.java`。
- API：`backend/src/main/java/com/nexumcraft/platform/skill/web/SkillController.java`、`SkillResponse.java`、新增版本请求/响应类型。
- 数据迁移：`backend/src/main/resources/db/migration/V15__skill_resource_versions.sql`。
- 后端测试：Skill 领域、服务、仓储和 Controller contract 测试。
- 前端：`frontend/src/modules/marketplace/skill.types.ts`、`api.ts`、`stores/marketplace.store.ts`、`SkillResourceCard.vue`、`SkillMarketplacePage.vue`、对应 spec。
- 文档：`apis/skill-marketplace.md`、OpenSpec change artifacts。

### Task 1: Add immutable version persistence and migration

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/skill/domain/SkillResourceVersion.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/skill/repository/SkillResourceVersionRepository.java`
- Create: `backend/src/main/resources/db/migration/V15__skill_resource_versions.sql`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/domain/SkillResource.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/domain/SkillErrorCode.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/repository/SkillResourcePersistenceTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/domain/SkillResourceTest.java`

- [ ] **Step 1: Write the failing persistence test**

Add a test that persists one logical Skill and two `SkillResourceVersion` rows, then asserts both version numbers, object keys, SHA values, and review states remain independently readable. Add a migration assertion that an existing v14 row receives exactly one v1 version row without deleting its object key.

- [ ] **Step 2: Run the focused test to verify it fails**

Run: `mvn -q -Dtest=SkillResourcePersistenceTest,SkillResourceTest test`

Expected: FAIL because the version entity, migration, repository, and duplicate-version constraint do not exist yet.

- [ ] **Step 3: Implement the version entity and migration**

Create `skill_resource_versions` with a platform-scoped foreign key, `(skill_resource_id, version)` unique constraint, immutable package metadata, review fields, `lock_version`, and indexes for review queries. Backfill v1 from every non-deleted `skill_resources` row. Keep the old columns as the current projection and add a `current_version` check/column only where needed for compatibility.

Implement `SkillResourceVersion` factory methods `create(...)`, `approve(...)`, `reject(...)`, `ensureApproved()`, and `ensureVersion(long)`; do not expose a mutator that can replace file metadata after construction. Add `DUPLICATE_VERSION_CONTENT` and `CURRENT_VERSION_REQUIRED` stable domain errors.

- [ ] **Step 4: Run the focused test to verify it passes**

Run: `mvn -q -Dtest=SkillResourcePersistenceTest,SkillResourceTest test`

Expected: PASS, with Flyway validating V1–V15 and the unique version constraint rejecting duplicate version numbers.

- [ ] **Step 5: Commit the persistence task**

```bash
git add backend/src/main/java/com/nexumcraft/platform/skill backend/src/main/resources/db/migration/V15__skill_resource_versions.sql backend/src/test/java/com/nexumcraft/platform/skill
git commit -m "✨ feat(skill): 建立不可变 Skill 版本存储\n\n为逻辑 Skill 增加独立版本表和 v1 数据迁移，保留历史 ZIP 与审核元数据，支撑后续版本隔离。\n\nRefs: OpenSpec skill-versioned-marketplace task 1.1"
```

### Task 2: Make backend upload, review, switch, list, and download version-aware

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillResourceService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillObjectKeys.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/repository/SkillResourceRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/web/SkillController.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/web/SkillResponse.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/skill/web/SkillVersionResponse.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/skill/web/SkillCurrentVersionRequest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/service/SkillResourceServiceTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/web/SkillControllerContractTest.java`

- [ ] **Step 1: Write failing service tests for version isolation**

Cover these concrete behaviors: uploading a different same-name ZIP creates version 2 and leaves enabled version 1 unchanged; identical SHA returns `DUPLICATE_VERSION_CONTENT`; reviewing version 2 does not change version 1; pending version 2 cannot become current; approving then switching version 2 changes the default projection without changing version 1; exact download opens version 1 after version 2 is current.

- [ ] **Step 2: Run the service tests to verify they fail**

Run: `mvn -q -Dtest=SkillResourceServiceTest,SkillControllerContractTest test`

Expected: FAIL because the service currently replaces/deletes the old object and has no version repository or version routes.

- [ ] **Step 3: Implement transactional version creation**

Lock the logical resource by normalized name, calculate `max(version) + 1`, validate duplicate SHA, write the object under `SkillObjectKeys.forResource(..., version)`, insert the immutable version row, and only initialize the logical resource projection for a brand-new Skill. On any storage/database failure delete only the new object. Preserve the current resource state for same-name uploads.

- [ ] **Step 4: Implement version-aware review and current-version switching**

Route review to a locked version row and use its own `lockVersion`. Add `listVersions`, `openVersionContent`, and `setCurrentVersion`; the latter must lock the logical resource, require an approved version, copy only the selected version metadata into the compatibility projection, and leave all version rows unchanged. Keep the old review/content routes as current-version compatibility adapters.

- [ ] **Step 5: Implement version-aware listing and deletion**

Query version rows with bounded pagination for the two review tabs, include a `current` flag and logical resource state in each response, and make deletion enumerate all version keys before removing metadata. Keep the resource visible if object cleanup fails and preserve stable error mapping.

- [ ] **Step 6: Run the backend focused tests to verify they pass**

Run: `mvn -q -Dtest=SkillResourceServiceTest,SkillControllerContractTest,SkillResourcePersistenceTest test`

Expected: PASS, including security checks for unauthenticated and read-only callers.

- [ ] **Step 7: Commit the backend behavior task**

```bash
git add backend/src/main/java/com/nexumcraft/platform/skill backend/src/test/java/com/nexumcraft/platform/skill
git commit -m "✨ feat(skill): 支持审核与当前版本切换\n\n将上传、审核、列表和下载改为版本感知，旧版本文件与已启用状态不再受同名上传影响。\n\nRefs: OpenSpec skill-versioned-marketplace task 1.2"
```

### Task 3: Update the marketplace frontend for version operations

**Files:**
- Modify: `frontend/src/modules/marketplace/skill.types.ts`
- Modify: `frontend/src/modules/marketplace/api.ts`
- Modify: `frontend/src/modules/marketplace/stores/marketplace.store.ts`
- Modify: `frontend/src/modules/marketplace/components/SkillResourceCard.vue`
- Modify: `frontend/src/modules/marketplace/pages/SkillMarketplacePage.vue`
- Test: `frontend/src/modules/marketplace/api.spec.ts`
- Test: `frontend/src/modules/marketplace/stores/marketplace.store.spec.ts`
- Test: `frontend/src/modules/marketplace/pages/MarketplacePages.spec.ts`

- [ ] **Step 1: Write failing frontend tests for version history and switching**

Assert that the API client calls `/versions`, exact version content, and `/current`; the store keeps version history keyed by Skill ID; the pending Tab displays a version number; and the page keeps the review/switch controls busy until the request succeeds.

- [ ] **Step 2: Run the focused frontend tests to verify they fail**

Run: `npm run test:unit -- src/modules/marketplace/api.spec.ts src/modules/marketplace/stores/marketplace.store.spec.ts src/modules/marketplace/pages/MarketplacePages.spec.ts`

Expected: FAIL because version types, API functions, store actions, and controls do not exist.

- [ ] **Step 3: Implement typed API and store actions**

Add `SkillVersion`, `SkillVersionQuery`, and `SkillCurrentVersionInput`; implement list versions, set current version, and exact-download URL helpers. Keep upload input as exactly one `File`. Use the existing store action lifecycle and pass only `skillId` into child components.

- [ ] **Step 4: Implement component-library version UI**

Use Element Plus `ElDrawer`, `ElTable`, `ElTag`, `ElButton`, `ElEmpty`, and existing feedback components for version history. Show current version, pending/rejected badges, SHA summary, reviewer data, and an explicit “设为当前版本” action only for approved non-current versions. Disable repeated actions, retain drawers during requests, and show retry-safe error messages.

- [ ] **Step 5: Run focused frontend tests to verify they pass**

Run: `npm run test:unit -- src/modules/marketplace/api.spec.ts src/modules/marketplace/stores/marketplace.store.spec.ts src/modules/marketplace/pages/MarketplacePages.spec.ts`

Expected: PASS with the existing two tabs, single ZIP upload, and no name/description/tag inputs regressed.

- [ ] **Step 6: Commit the frontend task**

```bash
git add frontend/src/modules/marketplace
git commit -m "✨ feat(skill): 增加版本历史与切换交互\n\n在 Skill 广场展示版本状态和审核信息，并通过组件库提供显式的当前版本切换。\n\nRefs: OpenSpec skill-versioned-marketplace task 1.3"
```

### Task 4: Update REST documentation and change artifacts

**Files:**
- Modify: `apis/skill-marketplace.md`
- Modify: `openspec/changes/skill-versioned-marketplace/tasks.md`
- Test: `openspec validate --all --strict`

- [ ] **Step 1: Document all version routes and compatibility behavior**

Update the module coverage table and endpoint chapters for version list, exact download, review, current switch, upload, default download, lifecycle, and errors. State that upload is single multipart `file`, version files are immutable, and project/session references are out of scope.

- [ ] **Step 2: Validate the documentation and specs**

Run: `openspec validate --all --strict`

Expected: PASS with no missing route coverage, no long requirement warning, and all task checkboxes parse correctly.

- [ ] **Step 3: Commit the documentation task**

```bash
git add apis/skill-marketplace.md openspec/changes/skill-versioned-marketplace docs/superpowers
git commit -m "📝 docs(skill): 补充不可变版本契约\n\n记录版本审核、当前切换、精确下载和未来会话快照的接口与验收规则。\n\nRefs: OpenSpec skill-versioned-marketplace task 1.4"
```

### Task 5: Run the full verification and audit the implementation

**Files:**
- Modify: only the implementation/test/documentation files listed in Tasks 1–4 when a verification finding requires a correction; preserve prior task boundaries.
- Test: backend and frontend full suites.

- [ ] **Step 1: Run all automated checks**

Run from `backend`: `mvn -q test`.
Run from `frontend`: `npm run test:unit`, `npm run typecheck`, and `npm run build`.
Run from repository root: `openspec validate --all --strict`.

Expected: all commands exit 0; existing chunk-size warnings are recorded but do not fail the build.

- [ ] **Step 2: Perform the plan/spec/code audit**

Check every requirement scenario against code and focused tests, especially old object retention, duplicate SHA, concurrent version numbering, review gate, exact download, default compatibility download, and pending-operation UI behavior. Apply `code-review-spec`, backend reliability, frontend interaction, logging, and REST documentation gates; fix all must-fix/should-fix findings and rerun affected checks.

- [ ] **Step 3: Mark the OpenSpec tasks complete and report evidence**

Change every completed task checkbox to `[x]`, run `openspec status --change skill-versioned-marketplace`, and record the test commands and results in the final handoff.

## Workflow follow-up

- Merge the completed task branches into the recorded `develop` integration branch only after the per-task audit passes.
- Restore the pre-existing local `backend/runtime/` stash without adding it to Git.
- Push `develop`, verify ancestry and clean status, then remove only the merged task worktree and local task branches allowed by the workflow.
- Archive the OpenSpec change after verification and confirm the archived spec is present on `develop`.
