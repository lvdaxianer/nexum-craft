# Skill Upload Package Metadata Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让 Skill 上传只接收 ZIP，并支持扁平包与唯一顶层目录包，自动从包名和 `SKILL.md` 生成名称与描述。

**Architecture:** 服务端在有界 ZIP 扫描中一次性完成布局识别、名称生成和 frontmatter 描述提取，资源服务使用 inspection 结果持久化；前端只负责通过 Element Plus `ElUpload` 选择一个 ZIP 并提交 `file`。现有审核、同名覆盖、Dinghai 存储和生命周期状态机保持不变。

**Tech Stack:** Java 21、Spring Boot、JUnit 5、Mockito、Vue 3 Composition API、TypeScript、Element Plus、Vitest、OpenSpec。

---

### Task 1: 后端 ZIP inspection 与自动元数据

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillPackageInspection.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillPackageValidator.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/service/SkillPackageValidatorTest.java`

- [ ] **Step 1: Write failing validator tests**

在 `SkillPackageValidatorTest` 增加以下行为测试：

```java
@Test
void shouldInspectFlatPackageUsingZipFilename() { /* root SKILL.md -> code-review */ }

@Test
void shouldInspectSingleDirectoryPackageUsingDirectoryName() { /* code-review/SKILL.md */ }

@Test
void shouldRejectMultipleTopLevelDirectoriesWithoutRootSkillMarkdown() { /* a/ and b/ */ }

@Test
void shouldRejectWrappedPackageWithRootFile() { /* README.md + code-review/SKILL.md */ }

@Test
void shouldExtractDescriptionFromSkillFrontmatter() { /* --- description: ... --- */ }
```

构造 ZIP 时使用现有 `ZipOutputStream` 测试辅助方法，断言 inspection 的包名、Skill Markdown 路径和描述；非法布局断言 `INVALID_RESOURCE`。

- [ ] **Step 2: Run the focused test and verify RED**

Run:

```bash
mvn -q -f backend/pom.xml -Dtest=SkillPackageValidatorTest test
```

Expected: FAIL because the current validator returns no inspection metadata and rejects the wrapped package.

- [ ] **Step 3: Implement the immutable inspection result and bounded scanner**

新增 `SkillPackageInspection` record，至少包含 `packageName`、`skillMarkdownEntry` 和 `description`。将 `validate(InputStream)` 改为返回 inspection；保留现有有界流、条目数、解压字节数、重复名称和路径安全校验。扫描完成后按以下顺序判断：

1. 存在精确 `SKILL.md` 时按扁平布局，名称由上传文件名在服务层去掉最终 `.zip` 后提供给 validator 或 inspection 生成。
2. 否则所有条目必须有同一个非空首段，不能有根级文件，并且必须存在 `<首段>/SKILL.md`。
3. 从 UTF-8 `SKILL.md` 的 `---` frontmatter 中读取 `description:` 标量；缺失时使用空字符串。

保持 `SKILL.md` 内容和描述提取在解压上限内，不执行 Markdown 内容。

- [ ] **Step 4: Run the focused test and verify GREEN**

Run the same Maven command and expect all validator tests to pass, including the existing unsafe path and size-limit cases.

- [ ] **Step 5: Commit the backend scanner**

```bash
git add backend/src/main/java/com/nexumcraft/platform/skill/service/SkillPackageInspection.java backend/src/main/java/com/nexumcraft/platform/skill/service/SkillPackageValidator.java backend/src/test/java/com/nexumcraft/platform/skill/service/SkillPackageValidatorTest.java
git commit -m "✨ feat(skill): 支持单目录 Skill 包解析"
```

### Task 2: 上传服务、Controller 契约与接口文档

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillUpload.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillResourceService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/web/SkillController.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/service/SkillResourceUploadServiceTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/web/SkillControllerContractTest.java`
- Modify: `apis/skill-marketplace.md`
- Modify: `backend/README.md`

- [ ] **Step 1: Write failing service and controller contract tests**

把测试上传命令改成只提供原始文件名、内容类型、长度和内容供应器，并增加断言：服务使用 inspection 派生名称/描述、tags 为 `[]`；Controller 的 multipart 请求只要求 `file`，不再读取 `name`、`description`、`tags`。

- [ ] **Step 2: Run focused backend tests and verify RED**

```bash
mvn -q -f backend/pom.xml -Dtest=SkillResourceUploadServiceTest,SkillControllerContractTest test
```

Expected: FAIL at the old `SkillUpload` constructor and old controller contract assertions.

- [ ] **Step 3: Implement the file-only upload flow**

让 `SkillUpload` 只携带文件元数据和内容供应器；Controller 创建该命令并调用服务。服务先扫描内容取得 inspection，再以 `SkillResourceDraft` 写入派生名称、描述和 `[]`，然后继续使用现有同名锁、Dinghai 写入、数据库事务和失败清理路径。对派生名称执行非空和 128 字符边界校验，失败返回 `SKILL_INVALID_RESOURCE`。

- [ ] **Step 4: Update the public API documentation**

在 `apis/skill-marketplace.md` 的上传章节删除 `name`、`description`、`tags` 表单字段，补充两种 ZIP 结构、100 MB 压缩包/500 MB 解压/2000 条目限制、`SKILL.md` frontmatter 描述来源、`curl --form file=@...` 示例和实际错误码。

- [ ] **Step 5: Run focused tests and verify GREEN**

```bash
mvn -q -f backend/pom.xml -Dtest=SkillResourceUploadServiceTest,SkillControllerContractTest,SkillPackageValidatorTest test
```

Expected: PASS, including storage failure cleanup, replacement rollback, flat/wrapped package metadata and file-only multipart contract.

- [ ] **Step 6: Commit the backend contract**

```bash
git add backend/src/main/java/com/nexumcraft/platform/skill/service/SkillUpload.java backend/src/main/java/com/nexumcraft/platform/skill/service/SkillResourceService.java backend/src/main/java/com/nexumcraft/platform/skill/web/SkillController.java backend/src/test/java/com/nexumcraft/platform/skill/service/SkillResourceUploadServiceTest.java backend/src/test/java/com/nexumcraft/platform/skill/web/SkillControllerContractTest.java apis/skill-marketplace.md backend/README.md
git commit -m "✨ feat(skill): 从上传包生成资源元数据"
```

### Task 3: 前端 Element Plus 上传入口

**Files:**
- Modify: `frontend/src/modules/marketplace/skill.types.ts`
- Modify: `frontend/src/modules/marketplace/api.ts`
- Modify: `frontend/src/modules/marketplace/components/SkillUploadDialog.vue`
- Modify: `frontend/src/modules/marketplace/pages/SkillMarketplacePage.vue`
- Modify: `frontend/src/modules/marketplace/skill-marketplace.spec.ts`
- Modify: `frontend/src/modules/marketplace/pages/MarketplacePages.spec.ts`
- Modify: `frontend/README.md`

- [ ] **Step 1: Write failing API and component tests**

更新测试使上传调用只传 `{ file }`，断言 `FormData` 只含 `file`；组件测试断言弹窗没有名称/描述/标签输入，存在 Element Plus 上传组件，上传失败后弹窗仍打开并可重试。

- [ ] **Step 2: Run focused frontend tests and verify RED**

```bash
cd frontend
npm run test:unit -- src/modules/marketplace/skill-marketplace.spec.ts src/modules/marketplace/pages/MarketplacePages.spec.ts
```

Expected: FAIL because the current API type requires metadata and the dialog renders a native input plus three metadata fields.

- [ ] **Step 3: Implement file-only API types and FormData**

将 `SkillUploadInput` 改为：

```ts
export interface SkillUploadInput {
  file: File
}
```

`uploadSkillResourceRequest` 仅 `form.set('file', input.file)`；页面上传处理保留现有 store 调用、成功刷新和错误提示。

- [ ] **Step 4: Replace the native input with Element Plus**

在 `SkillUploadDialog.vue` 使用 `ElUpload` 的手动上传模式、`limit=1`、`accept=".zip,application/zip"`，通过 `on-change`/`on-remove` 管理单个 `File`，使用 `ElAlert` 或现有错误语义展示校验失败。移除名称、描述、标签状态和字段；提交按钮在没有文件、提交中或请求失败时保持可理解的状态。弹窗在成功响应前不关闭。

- [ ] **Step 5: Update frontend copy and tests, then verify GREEN**

提示文本说明名称来自 ZIP 文件名或唯一顶层目录，描述来自 `SKILL.md`；组件测试覆盖空选择、选择后提交、重复提交锁定、服务端失败保留文件和成功关闭。

```bash
cd frontend
npm run test:unit -- src/modules/marketplace/skill-marketplace.spec.ts src/modules/marketplace/pages/MarketplacePages.spec.ts
npm run typecheck
```

- [ ] **Step 6: Commit the frontend upload flow**

```bash
git add frontend/src/modules/marketplace/skill.types.ts frontend/src/modules/marketplace/api.ts frontend/src/modules/marketplace/components/SkillUploadDialog.vue frontend/src/modules/marketplace/pages/SkillMarketplacePage.vue frontend/src/modules/marketplace/skill-marketplace.spec.ts frontend/src/modules/marketplace/pages/MarketplacePages.spec.ts frontend/README.md
git commit -m "✨ feat(frontend): 使用组件库上传 Skill 包"
```

### Task 4: 集成验证与交付审计

**Files:**
- Verify: `openspec/changes/skill-upload-package-metadata/tasks.md`
- Verify: all changed backend/frontend/API files

- [ ] **Step 1: Run full automated verification**

```bash
mvn -q -f backend/pom.xml test
cd frontend
npm run test:unit
npm run typecheck
npm run build
```

Expected: all backend tests, all frontend tests, typecheck and production build pass.

- [ ] **Step 2: Run real HTTP integration checks**

Against an isolated backend using PostgreSQL and Dinghai local storage, upload one flat ZIP and one single-directory ZIP. Verify both return `201` with derived name/description, `PENDING`/disabled/offline state; verify a package with two top-level directories returns `400 SKILL_INVALID_RESOURCE`; verify disabled same-name replacement still resets to pending and enabled same-name replacement still returns `409`.

- [ ] **Step 3: Review and mark completion**

Run `git diff --check`, `openspec validate skill-upload-package-metadata --strict`, review the REST contract against the Controller, mark completed OpenSpec tasks only after each focused test and audit passes, and record any unrelated worktree changes without modifying them.

- [ ] **Step 4: Commit integration verification**

```bash
git add openspec/changes/skill-upload-package-metadata/tasks.md
git commit -m "✅ test(skill): 完成上传包改造验证"
```

- [ ] **Step 5: Archive after final audit**

Sync the modified `platform/skill-marketplace` delta into the main spec, archive the completed change under `openspec/changes/archive/YYYY-MM-DD-skill-upload-package-metadata/`, run `openspec validate --all --strict`, and verify the worktree is clean.
