# 组织管理页面 Element Plus 组件化改造设计

## 背景

用户反馈 `/organization/departments`（部门架构）与 `/organization/users`（人员管理）视觉粗糙，要求“能用组件库就用组件库”。项目已安装 `element-plus ^2.14.9` 与 `@element-plus/icons-vue ^2.3.2`，但组织模块仍大量使用原生 `<select>`、原生 `<button>` 及无表头的 CSS Grid 行布局。

代码走查确认的具体问题：

1. **多级部门丢失**：`DepartmentTree.vue` 仅拼接两层 `children`，Mock 与真实数据中的第三级部门（如“支付小组”）不会渲染。
2. **原生表单控件**：部门、人员、角色抽屉使用原生 `<select>` / `<select multiple>` 与裸 `<label>`，高度、边框和排版不统一，且缺少 `ElForm` 内联校验。
3. **人员列表可读性与可用性差**：`UserTable.vue` 无表头、列对齐混乱；操作按钮与辅助文字仅约 `0.62rem–0.68rem`（9–10px）；窗口宽度 `< 56rem` 时直接隐藏角色、时间与启停操作列，导致窄屏无法管理用户。
4. **无效操作入口**：人员页头部存在无点击行为的“筛选”按钮。

本次改造仅调整前端布局、组件与交互，不修改后端接口与路由结构。

## 已确认决策

采用**方案 A：全面替换为 Element Plus 标准组件**，保持项目现有绿色主题令牌（`--color-accent` 等）与 `data-testid` 测试锚点。

### 1. 部门架构页（`/organization/departments`）

- **工具栏**：在“部门架构”面板头部右侧放置部门名称搜索框（`ElInput`，支持清空），搜索时过滤树并自动展开匹配节点。
- **部门树（`DepartmentTree.vue`）**：
  - 改为递归构建完整树结构，支持任意层级，修复三级部门丢失问题。
  - 节点左侧展示部门图标（`ElIcon` + `OfficeBuilding` / `Folder`），名称字号不低于 `12.5px`；右侧展示负责人（如有）与 `ElTag` 人数徽标。
  - 行尾操作使用 `ElButton`（link/text 类型）：新增子部门、编辑、删除（`type="danger"`）；默认弱化展示，行悬停或键盘聚焦时清晰可见，保证触屏与键盘可达。
  - 点击节点仍调用 `store.selectDepartment(node.id)` 联动人员目录；空数据使用 `ElEmpty`，刷新时保留已有树并显示加载状态。
- **部门抽屉表单**：
  - 使用 `ElForm` + `ElFormItem`（顶部标签），部门名称必填内联校验。
  - 上级部门改用 `ElTreeSelect`，树形展示可选父级，编辑时禁用自身及其后代节点，避免循环挂载。
  - 排序值改用 `ElInputNumber`（最小值 0，整数步进）。
  - 提交期间保持 `isCommandRefreshing` 加载态并禁止遮罩/Esc 误关闭，成功后关闭抽屉，失败保留表单内容。

### 2. 人员管理页（`/organization/users`）

- **工具栏**：移除无效的“筛选”按钮；面板头部展示当前部门与成员总数，提供成员姓名/账号关键字过滤（`ElInput`）及部门下拉筛选（`ElSelect`，可选“全部部门”，与点击部门树共用 `store.selectDepartment` 逻辑，清除选择时回到第一页加载全部人员）。
- **人员表格（`UserTable.vue`）**：
  - 使用带表头的 `ElTable`，稳定行键 `row-key="id"`；刷新期间已有数据保持挂载，不显示整表骨架屏。
  - 列定义：
    1. **成员**：`ElAvatar` 显示姓氏首字 + 展示名称（主文本）+ 登录账号（次要小字）。
    2. **所属部门**：`departmentName`。
    3. **角色**：`ElSelect` 选择角色并触发 `role-change`，正在提交时禁用重复操作。
    4. **状态**：`ElTag`（正常 `success` / 已禁用 `info`）。
    5. **最近活跃**：`lastActive`。
    6. **操作**：`ElButton` link 类型切换启用/禁用；禁用操作使用警告色并在点击后弹出 `ElMessageBox` 确认。
  - 空状态使用 `ElEmpty`，区分“当前部门暂无成员”与“无匹配搜索结果”。
  - 分页保留 `ElPagination`，对齐到底部右侧。
- **添加用户抽屉表单**：
  - 使用 `ElForm` + `ElFormItem`，登录名、初始密码、展示名称必填内联校验，密码支持明文切换。
  - 所属部门改为单选 `ElSelect`（可清空表示未分配）；初始角色改为多选 `ElSelect`（`multiple collapse-tags`）。

### 3. 角色管理抽屉同步（`RoleManagePage.vue`）

- 表单改用 `ElForm` + `ElFormItem`，角色编码、名称必填内联校验。
- 权限选择由原生多选框改为多选 `ElSelect`（`multiple collapse-tags filterable`），删除按钮保持 `type="danger"` 与二次确认。

### 4. 状态、可访问性与组件边界

- 所有保存、删除、启停、分配角色操作在请求期间禁用重复触发，并保留语义化 `role="alert"` / `role="status"` 反馈。
- 保留现有 `data-testid="organization-refresh"`、`organization-retry`、`organization-permission` 以及 `h1` 标题文本，兼容现有 E2E 与单元测试。
- 子组件（`DepartmentTree`、`UserTable`）继续只通过 `id` 与 store 交互，事件载荷保持 `edit(id)`、`remove(id)`、`create(id?)`、`statusChange(userId, status)`、`roleChange(userId, roleId)`。

### 5. 测试与验证

- 先补充/更新单元测试（TDD）：
  - 部门树能渲染第三级“支付小组”，搜索可过滤节点。
  - 部门、人员、角色表单校验失败时不发起请求，选择器使用 Element Plus 组件。
  - 人员列表在延迟刷新期间保持已有行 DOM 不被卸载。
- 运行 `npm run typecheck`、`npm run test:unit`、`npm run build`。
- 启动前端开发服务器，用 Playwright 对两个页面及抽屉进行截图核验（含空状态与 Mock 数据状态）。
