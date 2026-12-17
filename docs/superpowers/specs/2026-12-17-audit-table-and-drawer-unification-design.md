# 审计记录页重排与全局弹框抽屉化设计

## 背景

用户反馈 `/audit` 审计记录页视觉粗糙，并提出两点明确诉求：

1. 当前“登录日志 / 操作日志”切换条均分整行宽度，尺寸过大；列表表头与两行式卡片错位，辅助元数据字号过小（约 `9.6px`），扫读困难。
2. 详情及全站业务弹框目前使用居中 `ElDialog`，希望统一改为右侧抽屉（`ElDrawer`），与项目已有的 `PromptEditDrawer`、`ScenarioTemplateVersionHistoryDrawer` 保持一致。

本次只调整前端布局、样式与弹框容器，不修改后端接口、数据库及 URL 查询参数协议。

## 已确认决策

### 1. 审计记录页（方案 A：对齐的紧凑数据表）

- **页头**：保留 `h1`“审计记录”（压缩至约 `1.25rem`），描述与“保留策略：180 天”同一行弱化展示，消除与顶栏标题的视觉重复。
- **类型切换**：登录/操作日志改为左对齐的紧凑分段控件（整体宽约 `180px`、高约 `32px`），保留 `role="tablist"`、`aria-selected` 及原有 `data-testid`。
- **筛选工具栏**：搜索框固定约 `300px`，结果筛选约 `140px`，左侧搜索筛选、右侧显示“共 N 条记录”，去掉外层厚重卡片。
- **数据表**：表头与数据行共用 7 列网格：
  `类型 (64px) | 动作 (1.2fr) | 操作者 (1fr) | 对象 (1.2fr) | 时间 (170px) | IP / TraceId (1fr) | 结果 (84px)`
  - 操作者：姓名为主要文本，账号（`actorAccount`）为次要小字。
  - 对象：对象名称为主要文本，作用域（`scope`）为次要小字。
  - IP / TraceId：等宽字体小字，CSS 省略号截断并保留 `title` 完整提示；DOM 中保留完整文本以兼容现有测试。
  - 结果：绿色/红色状态圆点 + 文字；行尾用 `›` 提示可展开，整行 hover 使用低饱和浅灰绿。
- **响应式**：宽度 `< 900px` 时隐藏表头，行降级为双列摘要网格；`< 640px` 时筛选区纵向堆叠，元数据自动换行不丢字段。
- **详情**：由居中弹框改为右侧 `ElDrawer`，宽度 `min(100%, 36rem)`，字段分区展示，长 TraceId / User-Agent 自动换行。

### 2. 全局弹框统一迁移为右侧抽屉

将以下 11 个文件中的 12 处 `ElDialog` 全部替换为 `ElDrawer`（默认 `direction="rtl"`）：

- 详情与较宽表单（`size="min(100%, 36rem)"`）：
  - `modules/audit/pages/AuditLogPage.vue`（审计详情）
  - `modules/organization/pages/UserManagePage.vue`（添加用户）
  - `modules/organization/pages/RoleManagePage.vue`（新建/配置角色）
  - `modules/workspace/components/WorkspaceCloneDialog.vue`（克隆工作区）
  - `modules/marketplace/components/SkillUploadDialog.vue`（上传 Skill）
  - `modules/marketplace/pages/SkillMarketplacePage.vue`（审核 Skill）
  - `modules/marketplace/pages/PromptMarketplacePage.vue`（驳回 Prompt）
- 轻量表单与确认（`size="min(100%, 28rem)"`）：
  - `modules/organization/pages/DepartmentManagePage.vue`（新建/编辑部门）
  - `modules/session/components/SessionTagRail.vue`（标签编辑）
  - `modules/workspace/components/WorkspaceRenameDialog.vue`（重命名工作区）
  - `modules/workspace/components/WorkspaceVersionTimeline.vue`（生成版本、确认恢复版本两处）

统一交互规范：
- 抽屉采用“固定头部 + 可滚动主体 + 固定底部操作栏”结构；提交中（`submitting` / `saving` / `operation`）禁止点击遮罩或按 `Esc` 关闭。
- 保留所有现有 `data-testid`、`aria-label`、表单校验、错误内联提示及关闭后的状态重置逻辑。
- 全局在 `styles/global.scss` 补充抽屉基础令牌对齐（圆角、边框、遮罩、头部/底部间距），避免各页面重复覆盖。

### 3. 测试兼容与调整

- 单元测试中直接 stub `ElDialog` 的用例（`WorkspaceCloneDialog.spec.ts`、`WorkspaceRenameDialog.spec.ts`）改为 stub `ElDrawer`。
- 依赖“关闭后 DOM 不存在”断言的用例（如 `SessionWorkbenchPage.spec.ts` 对重命名弹框的检查）：在对应抽屉上启用 `destroy-on-close` 或配合 `v-if` 销毁，确保关闭后输入状态清空且断言成立。
- `MarketplacePages.spec.ts` 通过 `.el-overlay` 判断显隐，Element Plus 抽屉同样渲染 `.el-overlay`，保持 `data-testid` 不变即可兼容。
- 端到端测试（`audit-organization-real.spec.ts`、`core-flows.spec.ts`）基于角色与文本定位，保持标题层级和 `data-testid` 稳定。

## 验收标准

- 审计页表头与数据列严格对齐，Tab 为紧凑左对齐控件，正文辅助字号不低于 `12px`。
- 审计详情及全站原 `ElDialog` 均从右侧滑出，无居中弹框残留。
- 所有表单在抽屉内可正常填写、提交、展示错误并重试；提交中不可误关闭。
- `npm run typecheck`、`npm run test:unit`、`npm run build` 全部通过，并用 Playwright 截图核验审计列表页与详情抽屉的实际视觉效果。
