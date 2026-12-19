# 工作区与 Skill 上传改造实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 支持一个 ZIP 批量上传多个独立 Skill，清理工作区资料上传入口，并提供覆盖整个工作区的 Monaco 在线编辑器。

**Architecture:** Skill 上传在服务端完成 ZIP 有界扫描、按顶层 Skill 目录拆包、逐个资源持久化，并以批量响应返回。工作区资料继续写入 `references/raw/`，但不再限制扩展名或触发需求文档转换。在线编辑器以工作区根目录为文件系统边界，后端负责安全的目录读取、文本保存和递归删除，前端使用文件树、Monaco、多标签和工作区终端组成编辑界面。

**Tech Stack:** Java 21 / Spring Boot / JPA / ZIP streams / Vue 3 / TypeScript / Pinia / Element Plus / Monaco Editor / Vitest / JUnit / MockMvc。

---

## 范围与约束

- 当前 `develop` 是本次变更的集成分支；实现工作必须在专用 worktree 中完成。
- 工作区编辑器的根目录是完整工作区，包含 `git/`、`references/`、`artifacts/`、`other/` 和现有工作区元数据目录；`git/` 不是隐藏的 `.git/`。
- 隐藏的仓库控制目录 `.git/` 不作为普通编辑对象展示或删除；工作区中的普通 `git/` 目录及其子仓库正常展示。
- 每个多 Skill 顶层目录必须包含 `SKILL.md`；缺失、路径危险或资源超限时整包失败，不产生部分资源。
- 多 Skill ZIP 的每个顶层目录会生成一个独立 Skill 资源和一个独立 ZIP 内容对象；单 Skill 扁平 ZIP 继续兼容。
- 工作区编辑器只编辑可安全读取的文本文件；二进制文件可以出现在文件树中，但显示不可编辑状态。
- 删除文件夹采用递归删除，必须二次确认；工作区根目录不可删除。

## 任务 1：多 Skill ZIP 校验、拆包与批量上传

**Files:**

- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillPackageValidator.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillPackageInspection.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/SkillResourceService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/web/SkillController.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/service/SkillPackageValidatorTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/service/SkillResourceUploadServiceTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/web/SkillControllerContractTest.java`
- Modify: `frontend/src/modules/marketplace/skill.types.ts`
- Modify: `frontend/src/modules/marketplace/api.ts`
- Modify: `frontend/src/modules/marketplace/stores/marketplace.store.ts`
- Modify: `frontend/src/modules/marketplace/components/SkillUploadDialog.vue`
- Modify: `frontend/src/modules/marketplace/pages/SkillMarketplacePage.vue`
- Test: `frontend/src/modules/marketplace/pages/MarketplacePages.spec.ts`
- Test: `frontend/src/modules/marketplace/skill-marketplace.spec.ts`
- Modify: `apis/skill-marketplace.md`

### Step 1.1：先写 ZIP inspection RED 测试

- 在 `SkillPackageValidatorTest` 增加以下失败用例：
  - `A/SKILL.md`、`B/SKILL.md`、`C/SKILL.md` 识别为三个独立 Skill。
  - 顶层混入普通文件时失败。
  - 任一顶层目录缺少 `SKILL.md` 时失败。
  - 同一个目录重复 `SKILL.md`、目录名重复或路径含 `..` 时失败。
  - 每个 Skill 的名称、`SKILL.md` 描述和条目集合都被保留。
  - 原有扁平 `SKILL.md` 和单顶层目录 ZIP 仍然通过。
- 运行：

  ```bash
  cd backend
  ./mvnw -Dtest=SkillPackageValidatorTest test
  ```

- 预期：新增多目录断言在当前单资源 inspection 实现下失败，且失败原因指向缺少批量结构结果。

### Step 1.2：实现有界的多 Skill inspection 与独立 ZIP 构建

- 将 inspection 结果从单个 `SkillPackageInspection` 扩展为可表达多个 Skill 的结果，保留每个 Skill 的名称、`SKILL.md` 条目、描述和原始条目内容。
- 使用单次 `ZipInputStream` 扫描，继续执行压缩大小、条目数、总解压大小、重复路径、绝对路径、反斜杠路径、`.`/`..` 路径校验。
- 从标准化路径推导顶层目录：每个非空顶层目录必须有且只有一个直接子路径 `<name>/SKILL.md`；根目录文件与多层歧义结构拒绝。
- 将每个顶层目录重新打包成独立 ZIP，保留该目录内的相对层级和 `SKILL.md`，不把不可信路径直接写入目标文件系统。
- 保留原有单 Skill ZIP 的名称和描述推导逻辑。

### Step 1.3：为资源服务写批量上传 RED/GREEN 测试

- 在 `SkillResourceUploadServiceTest` 覆盖：三条资源都进入待审核、各自有独立对象 Key、每条资源有独立版本和摘要。
- 覆盖批次原子性：其中一个 Skill 非法、同名启用冲突或存储失败时，数据库和对象存储都不留下已创建的部分资源。
- 覆盖每条资源的描述长度、名称长度、同名覆盖、审核初始状态和审计数据。
- 先运行测试确认当前 `SkillResourceService.upload` 的单资源接口失败，再实现最小批量服务方法；单资源上传由批量方法统一复用，避免双重业务规则。

### Step 1.4：更新 Controller、DTO、前端 API 和上传交互

- `POST /api/v1/skills` 继续接收一个 `file` multipart part，但成功响应改为稳定的批量结构，例如 `{ skills: [...] }`，单 Skill 也返回同一结构。
- Controller 为每个创建的资源记录 `SKILL_UPLOADED` 审计事件；失败时不得记录成功上传审计。
- 前端 `SkillUploadInput` 保持单个 ZIP 文件输入；API adapter 将批量响应规范化为 `SkillResource[]`。
- 上传弹窗继续限制一次选择一个 ZIP，但成功提示改为展示“成功创建 N 个 Skill”和名称列表；失败时保留文件并允许重试。
- 更新 Skill 列表 store，使多个返回资源按稳定 ID合并，不覆盖现有资源状态。
- 更新 `apis/skill-marketplace.md`，说明多目录 ZIP 规则、批量响应、原子失败、鉴权、错误码和 curl 示例。

### Step 1.5：验证任务 1

```bash
cd backend
./mvnw -Dtest=SkillPackageValidatorTest,SkillResourceUploadServiceTest,SkillControllerContractTest test

cd ../frontend
pnpm test:unit -- src/modules/marketplace/pages/MarketplacePages.spec.ts src/modules/marketplace/skill-marketplace.spec.ts
pnpm typecheck
```

## 任务 2：工作区资料上传和旧入口清理

**Files:**

- Modify: `frontend/src/modules/workspace/components/WorkspaceDrawer.vue`
- Modify: `frontend/src/modules/workspace/components/WorkspaceCard.vue`
- Modify: `frontend/src/modules/workspace/api.ts`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceMaterialService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/web/WorkspaceController.java`
- Test: `frontend/src/modules/workspace/components/WorkspaceDrawer.spec.ts`
- Test: `backend/src/test/java/com/nexumcraft/platform/workspace/service/WorkspaceMaterialServiceTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/workspace/web/WorkspaceControllerTest.java`

### Step 2.1：先更新前端失败测试

- 修改 `WorkspaceDrawer.spec.ts`：使用 Markdown、TXT、PDF、图片和 ZIP 文件验证任意文件均可加入上传队列。
- 删除对 `convert-requirement` 的存在、启用或点击断言，新增断言确认页面不包含“转换需求文档”。
- 新增断言确认 `WorkspaceTaskStatus` 不再渲染在工作区详情和卡片中。
- 运行对应 Vitest 用例，确认当前 `accept` 限制、转换按钮和任务卡片导致预期失败。

### Step 2.2：实现资料上传界面收敛

- 移除 `ElUpload` 的扩展名 `accept` 限制，保留 `multiple`、拖拽、手动提交、失败重试和 `references/raw/` 目标路径。
- 将“原始需求材料”及“选择原始需求文档”改为“工作区资料”及“选择文件”。
- 删除 `startRequirementConversion`、`sourceMaterial`、转换按钮及其无用状态依赖。
- 从 `WorkspaceDrawer` 和 `WorkspaceCard` 移除 `WorkspaceTaskStatus` 展示；保留 store 中任务接口，除非编译检查证明已无调用方。
- 后端确认只按文件名安全化和工作区边界校验，不按扩展名拒绝；补充任意 MIME 类型和同名文件的测试。

### Step 2.3：验证任务 2

```bash
cd backend
./mvnw -Dtest=WorkspaceMaterialServiceTest,WorkspaceControllerTest test

cd ../frontend
pnpm test:unit -- src/modules/workspace/components/WorkspaceDrawer.spec.ts
pnpm typecheck
```

## 任务 3：整个工作区编辑器后端能力

**Files:**

- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/CodingWorkspaceService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/web/WorkspaceController.java`
- Modify or create: `backend/src/main/java/com/nexumcraft/platform/workspace/web/CodingFileResponse.java`
- Create if needed: `backend/src/main/java/com/nexumcraft/platform/workspace/web/CodingFileDeleteRequest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/workspace/web/CodingWorkspaceControllerTest.java`
- Modify: `apis/workbench-management.md`

### Step 3.1：先写文件树和删除 RED 测试

- 在 `CodingWorkspaceControllerTest` 建立包含 `git/nexum-ai-test/`、`references/raw/`、`artifacts/` 和普通文件的工作区。
- 验证 `GET /workspaces/{id}/coding` 返回完整相对路径，至少包含 `git/nexum-ai-test` 和其文件。
- 验证 `DELETE /workspaces/{id}/files/{fileId}` 可以删除文件和非根目录，并拒绝删除工作区根目录。
- 验证目录递归删除、`../`、绝对路径、符号链接越界、无权限工作区和二进制文本读取保护。
- 运行测试，确认当前没有删除路由时按预期失败。

### Step 3.2：实现安全读取、保存和删除

- 文件列表以工作区根目录为唯一边界，保留 `git/` 普通目录；过滤 `.git/` 等仓库控制目录，避免把 Git 元数据作为普通文件编辑。
- 路径解析使用规范化相对路径并校验 real path，拒绝越过工作区根目录的路径和符号链接。
- 保存只允许文本文件，继续限制单文件大小；为新内容建立父目录前先完成边界检查。
- 新增删除服务方法：确认目标存在、目标不是工作区根、目标在工作区内，然后递归删除并为每个变更触发同步/审计。
- 统一返回明确的验证、冲突、权限和内部错误码。
- 在 `apis/workbench-management.md` 增加文件树、保存、删除、路径边界和错误响应。

## 任务 4：Monaco 工作区编辑器前端

**Files:**

- Modify: `frontend/package.json`
- Modify: `frontend/src/main.ts`
- Modify: `frontend/src/modules/coding/api.ts`
- Modify: `frontend/src/modules/coding/stores/coding.store.ts`
- Modify: `frontend/src/modules/coding/components/CodeEditorPane.vue`
- Modify: `frontend/src/modules/coding/components/WorkspaceFileTree.vue`
- Modify: `frontend/src/modules/coding/pages/CodingWorkbenchPage.vue`
- Modify or create: `frontend/src/modules/coding/components/WorkspaceEditorDrawer.vue`（编辑器抽屉容器，从云端会话工具栏打开）
- Modify: `frontend/src/modules/session/pages/SessionPage.vue`（工具栏增加"编辑器"入口，与资源/终端并排）
- Modify: `frontend/src/modules/workspace/components/WorkspaceDrawer.vue`
- Modify: `frontend/src/modules/workspace/components/WorkspaceCard.vue`
- Test: `frontend/src/modules/coding/pages/CodingWorkbenchPage.spec.ts`
- Create: `frontend/src/modules/coding/components/WorkspaceFileTree.spec.ts`
- Create if needed: `frontend/src/modules/coding/components/CodeEditorPane.spec.ts`

### Step 4.1：先写文件树、删除和编辑器交互 RED 测试

- Monaco 编辑器核心无法在 happy-dom 中运行（依赖真实布局测量），单元测试一律通过编辑器适配层间接断言，不测 Monaco 内部。
- 验证文件树按 `git/nexum-ai-test/...` 等路径嵌套渲染，而不是扁平展示。
- 验证点击文件打开编辑器适配层，store 记录当前文件、语言、路径和未保存状态。
- 验证 `Ctrl/Cmd + S` 调用保存 API；保存失败保留草稿并显示重试。
- 验证删除按钮需要确认，确认后调用删除 API并移除节点；取消不改变文件树。
- 验证二进制文件显示不可编辑状态。
- 先运行 Vitest，确认原生 textarea 和当前 store 不满足新交互。

### Step 4.2：接入 Monaco 并实现编辑体验

- 引入 `monaco-editor`，**不使用 `vite-plugin-monaco-editor`**（该插件滞后于 Vite 8）；改为手动配置 worker：只注册主 editor worker（`monaco-editor/esm/vs/editor/editor.worker?worker`），本项目不做浏览器内 TS/Java 编译，不引入 ts/java 等重型 worker。
- 自写薄编辑器适配层组件包装 Monaco（约几十行，不引第三方 `monaco-editor-vue3` 类适配包）；Monaco 通过动态 import 在 coding 路由懒加载，只显式 import 需要的 language contribution（TypeScript、JavaScript、Vue、Java、JSON、Markdown、YAML、Shell、纯文本），不用 `monaco-editor` 全量入口。
- 用 Monaco 替换 `CodeEditorPane.vue` 的原生 textarea，启用行号、代码折叠、查找替换、基础快捷键、深色主题和最小化缩略图配置。
- store 维护当前文件、打开标签、每个文件的草稿和保存状态；切换文件前保留未保存标识。
- 文件树构建目录节点，提供文件选择和文件/目录删除操作；删除前用 Element Plus 确认弹窗。
- **编辑器就是编辑器**：移除右侧 Agent 面板与终端面板（云端会话页已有同等能力），编辑界面只保留文件树、编辑区和变更预览。
- **主入口为右侧抽屉**：从云端会话页工具栏（与“资源”“终端”并排）打开“编辑器”，以右侧抽屉呈现整个工作区编辑界面；抽屉支持放大到全屏，全屏/还原时 Monaco 必须重新 `layout()`，抽屉打开动画完成后也要触发一次 `layout()`，避免编辑器空白或错位。
- 独立路由页保留为深链形态，复用同一编辑器组件，但不作为主要入口；`WorkspaceDrawer`/`WorkspaceCard` 的入口可改为打开抽屉或跳转深链（以会话页抽屉为主）。
- 将旧的“Coding 工作台”文案收敛为“工作区编辑器”；入口打开整个工作区根目录。
- 不把 `.git/` 作为普通节点展示，但展示和操作普通 `git/` 目录。
- 真实 Monaco 交互（光标、补全、主题）由 Playwright e2e 覆盖，不放入 Vitest。

### Step 4.3：验证任务 4

```bash
cd frontend
pnpm test:unit -- src/modules/coding/pages/CodingWorkbenchPage.spec.ts src/modules/coding/components/WorkspaceFileTree.spec.ts src/modules/coding/components/CodeEditorPane.spec.ts
pnpm typecheck
pnpm build
```

- 构建产物检查：coding 路由拆分后，Monaco 相关 chunk 应为独立懒加载 chunk，初始入口 chunk 体积相对改造前不明显增长。

## 最终集成验证

- 后端：

  ```bash
  cd backend
  ./mvnw test
  ```

- 前端：

  ```bash
  cd frontend
  pnpm test:unit
  pnpm typecheck
  pnpm build
  ```

- 运行 API 文档覆盖检查，确保新增/修改的 Skill 和工作区 Controller 路由都映射到正确的模块文档。
- 执行计划一致性审计：逐项核对多 Skill ZIP、任意资料上传、转换入口移除、Agent Task 卡片移除、完整工作区文件树、Monaco 编辑、保存、删除和安全边界。
- 执行 `code-review-spec`、backend reliability、frontend interaction、REST API documentation 和 project hygiene 各适用门禁。
- 通过每个任务的 per-task audit 后，逐项标记 OpenSpec 任务完成，并按任务创建原子提交、合并回 `develop`。

## 暂不纳入范围

- 不实现浏览器内直接运行代码或完整 VS Code 插件系统。
- 不允许编辑或删除隐藏 `.git/` 仓库元数据。
- 不把资料上传自动转换成需求文档。
- 不新增独立的 Git 提交、推送、分支创建 UI；本次只编辑工作区文件并展示已有 Git 目录。
