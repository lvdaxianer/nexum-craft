# 前端原型基础实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建立使用 Vue 3、TypeScript 和 SCSS 的响应式 Nexum Craft 前端原型，通过 Mock API 跑通平台主要页面和 Coding 工作台流程。

**Architecture:** 前端采用按业务模块组织的 Vue 单页应用。路由页面只负责组合模块组件，状态和 Mock 数据通过 Pinia/API 适配层管理；后续接入 Spring Boot 时只替换 API 实现，不重写页面。Coding 工作台采用桌面三栏布局，并在平板和窄屏下切换为可折叠面板。

**Tech Stack:** Vue 3、Composition API、`<script setup lang="ts">`、Vite、Vue Router、Pinia、Element Plus、SCSS、Vitest、Playwright。

---

## 实施顺序

### Task 1: 前端工程与设计基线

**Files:**
- Create: `frontend/package.json`
- Create: `frontend/tsconfig.json`
- Create: `frontend/vite.config.ts`
- Create: `frontend/index.html`
- Create: `frontend/src/main.ts`
- Create: `frontend/src/styles/_variables.scss`
- Create: `frontend/src/styles/_mixins.scss`
- Create: `frontend/src/styles/global.scss`
- Create: `frontend/src/App.vue`
- Create: `frontend/src/env.d.ts`

- [x] 建立前端依赖和 Vite 构建配置。
- [x] 建立 SCSS 变量、断点、布局 mixin 和全局基础样式。
- [x] 注册 Vue Router、Pinia、Element Plus 和全局样式。
- [x] 运行类型检查和构建，确认空应用可以启动。

### Task 2: 应用壳层、认证和响应式导航

**Files:**
- Create: `frontend/src/router/index.ts`
- Create: `frontend/src/layouts/AuthLayout.vue`
- Create: `frontend/src/layouts/PlatformLayout.vue`
- Create: `frontend/src/components/navigation/AppSidebar.vue`
- Create: `frontend/src/components/navigation/AppHeader.vue`
- Create: `frontend/src/components/navigation/BreadcrumbBar.vue`
- Create: `frontend/src/modules/auth/pages/LoginPage.vue`
- Create: `frontend/src/modules/auth/stores/auth.store.ts`
- Create: `frontend/src/modules/auth/api.ts`

- [x] 实现本地 Mock 登录、退出和会话状态。
- [x] 实现桌面端侧栏、平板端折叠导航和窄屏端抽屉导航。
- [x] 处理加载、登录失败、权限不足和会话失效状态。
- [x] 为导航按钮提供键盘焦点、激活态和可访问名称。

### Task 3: 首页、组织和权限管理页面

**Files:**
- Create: `frontend/src/modules/dashboard/pages/DashboardPage.vue`
- Create: `frontend/src/modules/organization/pages/OrganizationPage.vue`
- Create: `frontend/src/modules/organization/components/DepartmentTree.vue`
- Create: `frontend/src/modules/organization/components/UserTable.vue`
- Create: `frontend/src/modules/organization/components/RolePermissionPanel.vue`
- Create: `frontend/src/modules/organization/stores/organization.store.ts`
- Create: `frontend/src/modules/organization/api.ts`

- [x] 展示最近项目、工作区、运行任务和审计摘要。
- [x] 实现多级部门树、用户列表、角色列表和权限配置 Mock 流程。
- [x] 列表使用分页模型，刷新时保留已有内容并显示局部忙碌状态。
- [x] 添加空数据、无权限和加载失败恢复路径。

### Task 4: 项目和工作区管理页面

**Files:**
- Create: `frontend/src/modules/project/pages/ProjectListPage.vue`
- Create: `frontend/src/modules/project/pages/ProjectCreatePage.vue`
- Create: `frontend/src/modules/project/pages/ProjectDetailPage.vue`
- Create: `frontend/src/modules/project/components/ProjectCreateForm.vue`
- Create: `frontend/src/modules/project/components/ProjectCard.vue`
- Create: `frontend/src/modules/workspace/pages/WorkspaceListPage.vue`
- Create: `frontend/src/modules/workspace/pages/WorkspaceCreatePage.vue`
- Create: `frontend/src/modules/workspace/pages/WorkspaceDetailPage.vue`
- Create: `frontend/src/modules/workspace/components/WorkspaceCard.vue`
- Create: `frontend/src/modules/workspace/components/WorkspaceCloneDialog.vue`
- Create: `frontend/src/modules/workspace/components/WorkspaceSnapshotPanel.vue`
- Create: `frontend/src/modules/workspace/components/WorkspaceTaskStatus.vue`
- Create: `frontend/src/modules/workspace/stores/workspace.store.ts`
- Create: `frontend/src/modules/workspace/stores/workspace.store.spec.ts`
- Create: `frontend/src/modules/workspace/api.ts`

- [x] 支持 Git、普通文件夹和空白探索三种项目类型。
- [x] 根据项目类型显示或隐藏 Git 操作。
- [x] 实现工作区创建、标签、克隆、快照和恢复的 Mock 交互。
- [x] 删除工作区必须经过明确确认，并使用一致的危险操作样式。
- [x] 长任务显示 queued、processing、completed、failed 和 cancelled 状态。

### Task 5: Coding 工作台

**Files:**
- Create: `frontend/src/modules/coding/pages/CodingWorkbenchPage.vue`
- Create: `frontend/src/modules/coding/components/WorkspaceFileTree.vue`
- Create: `frontend/src/modules/coding/components/CodeEditorPane.vue`
- Create: `frontend/src/modules/coding/components/AgentPanel.vue`
- Create: `frontend/src/modules/coding/components/TerminalPanel.vue`
- Create: `frontend/src/modules/coding/components/DiffPanel.vue`
- Create: `frontend/src/modules/coding/components/WorkbenchToolbar.vue`
- Create: `frontend/src/modules/coding/composables/useWorkbenchLayout.ts`
- Create: `frontend/src/modules/coding/composables/useAgentSession.ts`
- Create: `frontend/src/modules/coding/api.ts`
- Create: `frontend/src/modules/coding/stores/coding.store.ts`

- [x] 实现文件树、编辑器、Agent、终端、Diff 五个核心区域。
- [x] 桌面端使用三栏布局，平板端允许面板折叠，窄屏端使用底部面板切换。
- [x] 模拟文件打开、编辑、保存、Agent 消息、工具调用和终端输出。
- [x] 区分已保存、保存中、保存失败和未保存状态。
- [x] 处理 Agent 长任务、取消、失败重试和连接断开状态。

### Task 6: Skill、MCP、模型、设置和审计页面

**Files:**
- Create: `frontend/src/modules/marketplace/pages/SkillMarketplacePage.vue`
- Create: `frontend/src/modules/marketplace/pages/McpMarketplacePage.vue`
- Create: `frontend/src/modules/marketplace/pages/ModelMarketplacePage.vue`
- Create: `frontend/src/modules/marketplace/pages/MarketplacePage.vue`
- Create: `frontend/src/modules/marketplace/components/ResourceConfirmDialog.vue`
- Create: `frontend/src/modules/marketplace/stores/marketplace.store.ts`
- Create: `frontend/src/modules/settings/pages/PlatformSettingsPage.vue`
- Create: `frontend/src/modules/settings/stores/settings.store.ts`
- Create: `frontend/src/modules/audit/pages/AuditLogPage.vue`
- Create: `frontend/src/modules/audit/stores/audit.store.ts`
- Create: `frontend/src/modules/marketplace/pages/MarketplacePage.spec.ts`
- Create: `frontend/src/modules/settings/pages/PlatformSettingsPage.spec.ts`
- Create: `frontend/src/modules/audit/pages/AuditLogPage.spec.ts`
- Modify: `frontend/src/router/index.ts`

- [x] 实现公共 Skill、项目引用 Skill、MCP 授权和模型配置页面。
- [x] 实现平台根目录、运行环境和资源配额页面。
- [x] 实现审计筛选、分页、详情和空状态。
- [x] 对发布、启用、禁用和删除操作提供确认、忙碌和失败恢复状态。

### Task 7: Mock API、测试和响应式验收

**Files:**
- Create: `frontend/src/api/client.ts`
- Create: `frontend/src/api/index.ts`
- Create: `frontend/src/api/mock-api.ts`
- Create: `frontend/src/api/client.spec.ts`
- Create: `frontend/src/api/mock-api.spec.ts`
- Create: `frontend/src/mock/fixtures/auth.fixture.ts`
- Create: `frontend/src/mock/fixtures/coding.fixture.ts`
- Create: `frontend/src/mock/fixtures/project.fixture.ts`
- Create: `frontend/src/mock/fixtures/workspace.fixture.ts`
- Create: `frontend/src/mock/handlers/core.handlers.ts`
- Create: `frontend/src/modules/project/api.ts`
- Create: `frontend/src/modules/workspace/api.ts`
- Create: `frontend/src/modules/project/pages/ProjectListPage.spec.ts`
- Create: `frontend/src/modules/project/stores/project.store.spec.ts`
- Create: `frontend/playwright.config.ts`
- Create: `frontend/tests/e2e/core-flows.spec.ts`
- Modify: `frontend/src/modules/auth/api.ts`
- Modify: `frontend/src/modules/coding/api.ts`
- Modify: `frontend/src/modules/coding/stores/coding.store.ts`
- Modify: `frontend/src/modules/project/pages/ProjectCreatePage.vue`
- Modify: `frontend/src/modules/project/pages/ProjectDetailPage.vue`
- Modify: `frontend/src/modules/project/pages/ProjectListPage.vue`
- Modify: `frontend/src/modules/project/stores/project.store.ts`
- Modify: `frontend/src/modules/workspace/components/WorkspaceSnapshotPanel.vue`
- Modify: `frontend/src/modules/workspace/pages/WorkspaceCreatePage.vue`
- Modify: `frontend/src/modules/workspace/pages/WorkspaceDetailPage.vue`
- Modify: `frontend/src/modules/workspace/pages/WorkspaceListPage.vue`
- Modify: `frontend/src/modules/workspace/stores/workspace.store.ts`
- Modify: `frontend/vitest.config.ts`
- Modify: `.gitignore`

- [x] 统一核心页面经 Pinia/API 适配层调用 API Client，页面不直接读取 fixture。
- [x] 覆盖登录、创建项目、创建工作区、克隆工作区和 Coding 工作台核心状态。
- [x] 验证慢请求下按钮防重复提交、列表刷新不闪烁和失败可恢复。
- [x] 使用 Playwright 验证桌面、平板和窄屏视口布局无横向溢出。
- [x] 运行类型检查、单元测试、端到端测试和生产构建。

## 后续接口接入顺序

1. Spring Boot 登录、组织、人员、部门、角色和权限。
2. 项目、工作区、标签和项目成员。
3. 文件、上传、路径授权和工作区资源。
4. Git、克隆、快照和恢复。
5. Skill、MCP、模型和公司统一 Key。
6. Nexum Bridge Session、SSE、工具调用和 Agent 恢复。
7. Docker/Podman 工作区执行、配额和完整审计。

## 原型验收标准

- 所有规划页面均有可访问路由。
- 所有核心流程可以在 Mock API 下完整跑通。
- 页面样式统一使用 SCSS，不使用散落的内联样式作为主要布局方案。
- 桌面、平板、手机窄屏下无主要内容横向溢出。
- 关键操作具备 loading、success、error、empty、permission-denied 状态。
- 前端实现不依赖真实 Spring 或 Nexum 接口。
- Mock API 与未来真实 API 使用同一套数据契约。
