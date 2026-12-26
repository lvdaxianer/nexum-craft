# Tasks

## 1. 后端会话监控聚合接口（任务分支 T1）

- [x] 1.1 实现 `GET /api/v1/session-monitors`（`page`/`size` 校验 `size` 1–10，`menu:sessions` 或 `menu:projects` 任一权限策略与归属过滤），包含两来源批量候选 JPQL 查询（`Pageable` LIMIT，零 N+1）、非阻塞 `sendAsync` Runtime `/state` 网关（连接/请求/整体超时、信号量并发上限、MDC 回调透传与清理、DEBUG 正常/汇总 WARN 降级日志）、带抖动的 2.5s TTL 缓存与单飞重载、最近快照 `stale` 降级、优先级排序与 `hasNext` 分页响应；先写并运行 Controller 契约、权限策略、网关超时/解析和 Service 排序/归属/降级/缓存单测确认 RED，再最小实现 GREEN；补齐 `apis/session-management.md` 中 `SessionMonitorController` 覆盖行与完整端点章节（含 curl 与错误示例），用 `mvn -q -Dtest='*SessionMonitor*,ApiAuthorization*' test` 及相关既有会话/权限测试通过验证；本任务提交同时携带 OpenSpec 规划文件与实施计划文件。

## 2. 工作区文件树折叠与深目录整改（任务分支 T2）

- [x] 2.1 新增纯函数 `file-tree-view.ts`（单链目录合并、视图 `displayName` 与真实 `path` 分离、搜索过滤、活动文件祖先路径提取）并先写单测确认 RED；实现 `FileTreeNode.vue` 真实折叠/`aria-expanded`/键盘切换/缩进封顶/去掉「二进制」文字徽标并补全悬停与 aria 说明/弹性省略文件名/固定操作位宽，更新 `WorkspaceFileTree.vue`（按工作区 localStorage 展开记忆、默认收起、搜索临时展开且不破坏记忆、全部收起、合并目录真实路径右键新建与删除、活动文件祖先自动展开）与 `WorkspaceEditorBody.vue` 列宽 `minmax(15rem, 20rem)`；更新中英文 i18n 键并运行 `npm run test:unit -- FileTree WorkspaceFileTree WorkspaceEditorBody coding.store`、`npm run typecheck` 通过，且在 Chromium 用深目录+长哈希二进制文件截图验证 1280/1440/1920 无换行徽标与横向溢出。

## 3. 会话监控 Store、订阅调度与缓存模型（任务分支 T3）

- [x] 3.1 新建 `frontend/src/modules/session-focus/` 基础模块：`types.ts`（目标键严格校验解析与格式化）、`api.ts`（调用 `/session-monitors`）、`cache-preference.ts`（`chatCacheLimit` 默认 10、范围 2–20 本机持久化与小卡片收起偏好）、`monitor.store.ts`（固定 `page=0,size=10` 轮询、页面可见性暂停/恢复、稳定键增量合并保留未变行引用、过期请求序号忽略、失败保留旧列表与 ≤30s 指数退避、`reset` 全量清理）、`progress-hub.ts`（`MAX_LIVE_SSE = 4` 预算、当前聊天 adapter 事件 tap 转发不重复开流、后台高优流分配与超额 abort、`afterSequence` 游标与 `onGap` 快照对齐、事件到状态/进展文本映射、AbortError 正常忽略）；先写 Vitest 假时钟与流测试确认 RED，实现 GREEN 后运行对应单测与 `npm run typecheck` 通过。

## 4. 联动小卡片、原生聊天抽屉与缓存接入（任务分支 T4）

- [x] 4.1 抽取共享 `withQuickSessionAutoTitle` 并保持 `SessionChatPane` 行为不变；实现 `chat-session-loader.ts`（工作区绑定加载、个人 Skill 同步成功门槛、源准备防重恢复、`sessionBinding.sessionId`；快速会话加载、个人 Skill 同步、自动命名、`session.id`、桥接 adapter；归档只读与错误重试），仅接收 `targetKey` 的 `SessionFocusChatView.vue`、`SessionFocusChatHost.vue`（热槽常驻 DOM `v-show` + `<KeepAlive :max="warmKeepAliveMax">` 温槽互斥、pin 热槽切换）、`SessionFocusMiniCard.vue`（最多 10 行标题/状态/一句进展、键盘可达、无监控项隐藏）、`SessionFocusDock.vue`（非模态常驻 `<aside role="dialog" aria-modal="false">`、自定义 dock 同组靠右联动 CSS 及组件库检索证据落地、窄屏临时收起、reduced-motion、ESC 分层与焦点归还、`focusSession` query 同步与浏览器前进后退/刷新恢复、当前页同会话聚焦原实例不重复挂载），`SessionCachePreferenceControl.vue` 挂入 `AppHeader` 用户菜单，`SessionFocusDock` 挂入 `PlatformLayout` 并在登出/无认证时停止监控；全部文案走 zh/en i18n 键；先写组件/集成单测确认 RED，GREEN 后运行全量前端单测、`npm run typecheck`、`npm run build`，并运行新增 Playwright E2E 覆盖草稿/滚动热缓存保留、最多 10 条两类来源显示、联动 dock 位置（关闭居右下/打开相邻 12px 且无重叠）、原生聊天复用、URL 恢复与同会话去重以及深目录文件树 1280/1440/1920 截图验收。

## Workflow follow-up

- 完成最终一致性审计、验证集成结果后，在独立归档任务 worktree 中执行 OpenSpec 归档（将两个新能力同步到 `openspec/specs/`）并按同一任务分支规范提交合并回 `develop`。
- 最终确认工作区干净、`develop` 包含全部任务合并、汇总已完成任务与未完成任务（应为空）的最终审计报告。
