# Design

## Context

See `proposal.md` for the motivation and scope. 当前页面由 `ModelMarketplacePage.vue` 直接渲染模型卡片，`marketplace.store.ts` 仅提供模型启停和全局唯一默认状态，模型记录还没有类型、能力标签、描述和上下文数值等管理字段。项目已使用 Vue 3、`script setup`、TypeScript、Pinia 和 Element Plus，且本阶段以 Mock 状态完成前端原型。

## Goals / Non-Goals

**Goals:**

- 用一个清晰的模型管理容器协调筛选、抽屉、列表和操作反馈。
- 新增和编辑统一使用右侧 `ElDrawer`，抽屉内部使用 `ElForm` 和字段级校验。
- 在 store 中集中维护模型增删改、启停和按类型唯一默认模型的状态规则。
- 为异步操作提供 pending、成功、失败、空状态和删除确认反馈。
- 保留后续 Spring API 接入所需的稳定模型字段和动作边界。

**Non-Goals:**

- 本变更不实现 Spring Controller、数据库持久化或真实模型连通性测试。
- 本变更不实现项目级模型授权和工作区级模型覆盖。
- 本变更不展示、编辑或保存公司统一 Key 原文。

## Decisions

### 1. 保留卡片布局，增加管理工具栏

模型数量当前较少且现有视觉基线是卡片式模型广场，因此保留卡片布局，在页面顶部增加新增按钮、关键字搜索、类型筛选和状态筛选。相比立即切换表格，卡片可以继续突出模型能力和默认状态；后续模型数量扩大时可在同一 store 之上替换列表呈现层。

### 2. 抽屉表单作为唯一编辑入口

新增和编辑都打开同一个 `ModelFormDrawer`，通过 `mode` 和模型 ID 区分场景。表单只接收稳定的模型 ID 和初始模式，不让卡片组件持有或修改完整实体；提交事件由容器交给 store 处理。抽屉在提交成功后关闭，失败时保留输入和错误信息。

表单字段包括：模型名称、模型标识、模型类型、服务来源、上下文长度、能力标签、描述、启用状态和“设为默认”。服务凭据只显示平台统一托管提示，不提供 Key 输入框。

### 3. Store 负责业务不变量

`ModelRecord` 增加 `type`、`capabilities`、`description`、`contextWindow` 等字段。`setModelDefault` 只允许启用模型，并仅取消同类型模型的默认标记；`setModelEnabled` 拒绝停用默认模型；`removeModel` 拒绝删除默认模型。新增和编辑时由 store 检查模型标识的重复性，避免页面绕过规则。

### 4. 使用 Element Plus 现有交互原语

使用 `ElDrawer`、`ElForm`、`ElFormItem`、`ElInput`、`ElSelect`、`ElInputNumber`、`ElTag`、`ElMessageBox` 和 `ElMessage`，不重新实现抽屉、表单校验或确认弹框。所有状态变更按钮在 pending 期间禁用并显示加载状态，删除确认框在操作完成前保持打开。

### 5. 先完成 Mock 闭环，再接后端

页面通过 Pinia store 模拟成功状态变更，保留“列表查询、创建、更新、动作操作、删除”这些未来 API 对应的边界。这样可以先验证原型交互，后续把 store 内部实现替换成 API 调用而不改变页面组件契约。

## Risks / Trade-offs

- [Mock 状态刷新后丢失] → 本阶段明确属于前端原型；后端接入阶段再引入持久化和接口错误恢复。
- [卡片布局在模型很多时变拥挤] → 当前用筛选和响应式网格控制范围，后续可复用 store 改成分页表格。
- [默认模型规则与后端并发请求不一致] → 当前 store 保证单线程交互下的不变量；后端阶段必须用事务和唯一约束再次保证。
- [删除/停用动作误操作] → 默认模型直接禁用操作入口，删除使用明确确认框并在 pending 期间锁定操作。

## Migration Plan

1. 扩展前端模型类型和 Mock store，保持现有模型种子数据可展示。
2. 将模型广场页面替换为带筛选、卡片操作和右侧表单抽屉的管理界面。
3. 运行模型页面测试、前端类型检查和构建验证。
4. 后续接入后端时，把 store 的 Mock 动作替换为对应 API，并保留相同的表单和动作契约。

## Open Questions

无。平台级默认模型、默认模型保护和本阶段不接后端的边界已在需求中确定。
