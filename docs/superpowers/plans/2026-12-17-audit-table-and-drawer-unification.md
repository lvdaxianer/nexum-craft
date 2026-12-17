# 审计记录页重排与全局弹框抽屉化 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 `/audit` 审计页改为紧凑的 7 列对齐数据表与右侧详情抽屉，并把全站 12 处居中 `ElDialog` 统一迁移为右侧 `ElDrawer`。

**Architecture:** 仅修改 Vue 单文件组件的模板与 scoped SCSS，复用 Element Plus 的 `ElDrawer`（默认 `rtl`）。在 `global.scss` 提供统一抽屉布局变量，保留全部 `data-testid`、URL 查询参数和表单状态逻辑；对依赖 `ElDialog` stub 或关闭后 DOM 卸载的测试做同步适配。

**Tech Stack:** Vue 3.5 (`<script setup>`)、Element Plus 2.14、SCSS、Vitest + `@vue/test-utils`、Playwright。

**Spec:** `docs/superpowers/specs/2026-12-17-audit-table-and-drawer-unification-design.md`

---

### Task 1: 全局抽屉基础样式与审计记录页重排

**Files:**
- Modify: `frontend/src/styles/global.scss`
- Modify: `frontend/src/modules/audit/pages/AuditLogPage.vue`
- Test: `frontend/src/modules/audit/pages/AuditLogPage.spec.ts`

- [x] **Step 1: 补充全局抽屉样式令牌**

在 `frontend/src/styles/global.scss` 末尾追加 `.el-drawer` 背景、头部/主体/底部内边距与边框规则，使各业务抽屉默认具备“固定头 + 滚动主体 + 固定底栏”的 flex 布局。

- [x] **Step 2: 重排 `AuditLogPage.vue` 模板与样式**

1. 将 `ElDialog` 导入替换为 `ElDrawer`；详情改用 `<ElDrawer size="min(100%, 36rem)" :show-close="false" destroy-on-close @close="closeDetail">`，保留 `AUDIT EVENT` 头部与 `h2` 标题。
2. 页头保留 `<h1>审计记录</h1>`，缩小字号并将描述与保留策略合并为单行次级信息。
3. `.audit-tabs` 改为 `width: fit-content` 的紧凑分段控件（按钮高约 `2rem`，不再 `flex: 1` 均分整行）。
4. `.audit-toolbar` 改为单行 flex：搜索框 `max-width: 20rem`，结果下拉 `width: 9.5rem`，计数靠右。
5. 表头与行统一为 7 列 CSS Grid：
   `grid-template-columns: 4rem minmax(8rem, 1.2fr) minmax(7rem, 1fr) minmax(8rem, 1.2fr) 10.5rem minmax(8rem, 1fr) 5rem;`
   行主体从“两行卡片”改为单行 7 列：类型徽标、动作、操作者（姓名+账号）、对象（名称+作用域）、时间、IP/TraceId（等宽截断+`title`）、状态圆点+文字+`›`。
6. `@media (max-width: 56rem)` 下隐藏表头并将行降级为双列网格；`@media (max-width: 40rem)` 下工具栏纵向排列。

- [x] **Step 3: 运行审计页单测与类型检查**

Run: `cd frontend && npx vitest run src/modules/audit/pages/AuditLogPage.spec.ts && npm run typecheck`
Expected: 5 个测试全部 PASS（`h1`、行内 IP/TraceId、Tab 切换、URL 恢复、错误重试均不回归）。

- [x] **Step 4: Commit**

```bash
git add frontend/src/styles/global.scss frontend/src/modules/audit/pages/AuditLogPage.vue
git commit -m "✨ feat(audit): 重排审计数据表并改用右侧详情抽屉"
```

---

### Task 2: 组织管理模块弹框抽屉化

**Files:**
- Modify: `frontend/src/modules/organization/pages/DepartmentManagePage.vue`
- Modify: `frontend/src/modules/organization/pages/RoleManagePage.vue`
- Modify: `frontend/src/modules/organization/pages/UserManagePage.vue`

- [x] **Step 1: 替换三个页面的 `ElDialog` 为 `ElDrawer`**

- 同步更新 `element-plus` 导入（移除 `ElDialog`，加入 `ElDrawer`）。
- `DepartmentManagePage.vue`：`size="min(100%, 28rem)"`，`destroy-on-close`，保留 `:close-on-click-modal="false"` 与表单提交逻辑。
- `RoleManagePage.vue`、`UserManagePage.vue`：`size="min(100%, 36rem)"`，`destroy-on-close`，保留原有表单字段、权限多选与底部“保存/取消”按钮。

- [x] **Step 2: 验证组织模块测试与类型检查**

Run: `cd frontend && npm run typecheck && npx vitest run src/modules/organization`
Expected: PASS（若目录下无单测则至少通过 `vue-tsc` 编译）。

- [x] **Step 3: Commit**

```bash
git add frontend/src/modules/organization/pages/
git commit -m "♻️ refactor(organization): 部门角色用户弹框改为右侧抽屉"
```

---

### Task 3: 工作区与会话模块弹框抽屉化及测试适配

**Files:**
- Modify: `frontend/src/modules/workspace/components/WorkspaceRenameDialog.vue`
- Modify: `frontend/src/modules/workspace/components/WorkspaceCloneDialog.vue`
- Modify: `frontend/src/modules/workspace/components/WorkspaceVersionTimeline.vue`
- Modify: `frontend/src/modules/session/components/SessionTagRail.vue`
- Test: `frontend/src/modules/workspace/components/WorkspaceRenameDialog.spec.ts`
- Test: `frontend/src/modules/workspace/components/WorkspaceCloneDialog.spec.ts`

- [x] **Step 1: 更新受影响的单元测试（TDD）**

1. `WorkspaceRenameDialog.spec.ts`、`WorkspaceCloneDialog.spec.ts` 中的 `stubs: { ElDialog: ... }` 改为 `stubs: { ElDrawer: { template: '<div><slot name="header" /><slot /><slot name="footer" /></div>' } }`。
2. 运行 `cd frontend && npx vitest run src/modules/workspace/components/WorkspaceRenameDialog.spec.ts src/modules/workspace/components/WorkspaceCloneDialog.spec.ts`，确认因组件尚未替换而失败或行为待更新。

- [x] **Step 2: 迁移四个组件**

1. `WorkspaceRenameDialog.vue`：外层保留 `v-if="open"` 和 `data-testid="workspace-rename-dialog"`，内部改用 `<ElDrawer size="min(100%, 28rem)" destroy-on-close>`，样式选择器从 `.el-dialog` 改为 `.el-drawer`。
2. `WorkspaceCloneDialog.vue`：改用 `<ElDrawer size="min(100%, 36rem)" destroy-on-close :close-on-click-modal="!submitting" :close-on-press-escape="!submitting">`。
3. `WorkspaceVersionTimeline.vue`：生成版本与确认恢复版本两处改用 `ElDrawer`（`28rem`），保留 `#footer` 与 `workspace-version-restore-dialog` 等 `data-testid`。
4. `SessionTagRail.vue`：标签编辑改用 `<ElDrawer v-model="editorOpen" :title="dialogTitle" size="min(100%, 28rem)" destroy-on-close>`。

- [x] **Step 3: 运行工作区与会话测试**

Run: `cd frontend && npx vitest run src/modules/workspace src/modules/session`
Expected: 全部 PASS（重点验证 `SessionWorkbenchPage.spec.ts` 重命名弹框关闭后 DOM 销毁、Esc 关闭及错误保留输入）。

- [x] **Step 4: Commit**

```bash
git add frontend/src/modules/workspace frontend/src/modules/session
git commit -m "♻️ refactor(workspace): 工作区与会话弹框统一改为右侧抽屉"
```

---

### Task 4: 广场模块弹框抽屉化与端到端视觉验收

**Files:**
- Modify: `frontend/src/modules/marketplace/components/SkillUploadDialog.vue`
- Modify: `frontend/src/modules/marketplace/pages/SkillMarketplacePage.vue`
- Modify: `frontend/src/modules/marketplace/pages/PromptMarketplacePage.vue`

- [x] **Step 1: 迁移广场三处弹框**

1. `SkillUploadDialog.vue`：`ElDrawer` `size="min(100%, 36rem)"`，保留 `destroy-on-close`、拖拽上传与 `skill-upload-dialog` / `skill-upload-form` 等测试标识。
2. `SkillMarketplacePage.vue`：审核弹框改为 `ElDrawer` `size="min(100%, 36rem)"`，保留 `skill-review-dialog` 与 `skill-review-submit`。
3. `PromptMarketplacePage.vue`：驳回弹框改为 `ElDrawer` `size="min(100%, 36rem)"`，操作按钮放入 `#footer`。

- [x] **Step 2: 运行广场模块单测**

Run: `cd frontend && npx vitest run src/modules/marketplace`
Expected: 全部 PASS（含 `.el-overlay` 显隐判断与上传失败保留抽屉）。

- [x] **Step 3: 全量验证与浏览器截图核验**

Run: `cd frontend && npm run typecheck && npm run test:unit && npm run build`
Expected: 类型检查 0 错误、单测全绿、生产构建成功。
使用 Playwright 打开 `http://localhost:11112/audit`（桌面 1440×900 与窄屏 390×844），截图确认：Tab 紧凑左对齐、7 列表格对齐、右侧详情抽屉滑出正常。

- [x] **Step 4: Commit**

```bash
git add frontend/src/modules/marketplace
git commit -m "♻️ refactor(marketplace): 上传审核与驳回弹框改为右侧抽屉"
```
