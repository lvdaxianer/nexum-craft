# Proposal

## Why

用户在同时推进多个项目工作区会话和独立快速会话时，一旦离开当前聊天页就失去对后台任务进度、待审批与完成结果的持续感知；重新找到会话再打开还会销毁当前聊天视图。与此同时，工作区编辑器文件树把所有目录永久展开，深层单链目录不断缩进，二进制文字徽标被挤压换行，导致深层文件几乎无法辨认。

## What Changes

- 新增跨来源会话监控聚合接口 `GET /api/v1/session-monitors`：合并当前主体可访问的工作区活动会话与个人快速活动会话，服务端读取 Runtime 状态并按优先级返回最多 10 条有界结果，支持显式 `page`/`size` 查询参数（`size` 上限 10）。
- 新增全局并行会话聚焦组件，挂载在平台布局中、跨路由常驻：左/右侧靠右联动的小卡片默认展示会话标题、状态与一句真实进展；小卡片可手动收起。
- 小卡片与右侧非模态会话抽屉组成同一右侧停靠组：抽屉关闭时小卡片贴右下角；抽屉打开时两者一起向左移动，小卡片紧挨抽屉左侧 12px，底边对齐。抽屉内 100% 复用现有 `<AgentChatSurface>`（`<nexum-chat>`），不自定义气泡、工具卡、审批卡或输入框。
- 抽屉按两类会话各自现有规则初始化 adapter、`session-id`、个人 Skill 同步与归档只读态；打开动作重新打开同一平台会话目标，绝不新建或 Fork 会话。
- 聊天视图仅缓存聊天部分：聊天视图缓存上限默认 10、可在平台设置中配置（2–20）；最多 2 个热缓存槽常驻 DOM 只切显隐（前 2 个打开的会话自动进入，可在抽屉顶栏固定/移出替换），其余走外层 `<KeepAlive>` 温缓存并通过快照与 `afterSequence` 恢复；LRU 淘汰只释放浏览器视图，不终止服务端任务。
- 进度更新使用 `nexum-ai` `subscribeEvents` 优先订阅高优会话并共享当前抽屉聊天的事件流，配合后端有界快照轮询；全局持续 SSE 并发受控不超过 4 条，页面隐藏时暂停轮询、断线指数退避。
- 整改工作区文件树：目录支持真实展开/收起并按工作区记忆，默认仅展开第一层并自动展开当前活动文件祖先，支持「全部收起」；单链目录合并成一行显示；视觉缩进封顶；移除会被挤压换行的「二进制」文字徽标（保留 `B` 图标、tooltip 与可访问名称）；文件名列启用弹性收缩省略；文件树列宽调整为 `minmax(15rem, 20rem)`。

## Capabilities

### New Capabilities
- `platform/parallel-session-focus`: 跨项目会话与快速会话的有界监控聚合、联动小卡片与原生聊天抽屉、分层视图缓存与受控进度订阅。
- `platform/workspace-file-tree-navigation`: 工作区编辑器文件树的可折叠导航、单链目录合并、深度缩进与窄栏可读性。

### Modified Capabilities

无。现有 `workbench-real-api` 的文件数据与 `binary` 字段契约不变；`quick-session-mode` 与工作台页面自身行为保持兼容。

## Impact

- 后端：新增监控 Controller、响应 DTO、候选 Repository 查询、Runtime 状态非阻塞拉取网关、有界短 TTL 缓存与专用权限策略（`menu:sessions` 或 `menu:projects` 任一即可，内部再按主体归属/管理员范围过滤）；同步更新 `apis/session-management.md`。
- 前端：新增监控 Store、联动 dock、小卡片、会话抽屉与缓存宿主、会话目标解析器、设置项；挂载到 `PlatformLayout`；新增中英文 i18n 键。
- 工作区编辑器：修改 `FileTreeNode.vue`、`WorkspaceFileTree.vue`、`WorkspaceEditorBody.vue` 与对应单测；API 文件树返回结构不变。
- 不新增数据库表或迁移、不新增第三方依赖、不新增环境变量。
