# Design

## Context

参见 `proposal.md` 的动机与两个能力规格。影响方案形态的既有代码事实：

- 两类会话并存：工作区会话绑定 `SessionBinding`（表 `nexum_session_bindings`，按 `workspaceId` 定位，运行态需查 Runtime `/state`，`binding.sessionId` 才是 Runtime 会话 ID）；快速会话 `ConversationSession`（平台 `id` 与 `runtimeSessionId` 分离，桥接 `ConversationSessionNexumBridgeService` 会把路径中的平台 `id` 替换为 `runtimeSessionId`）。`SessionChatPane.vue` 给 `<AgentChatSurface>` 传 `session.id`；`SessionWorkbenchPage.vue` 传 `binding.sessionId`，且先完成个人 Skill 同步再挂载聊天。
- `<AgentChatSurface>` 内嵌 `<nexum-chat>` 自定义元素。`nexum-ai` 1.2.0 的 `NexumChatElement.disconnectedCallback()` 会执行 `dispose()`、`MDC`/流清理并 `replaceChildren()`。因此把 `<nexum-chat>` 放进原生 `<KeepAlive>` 后，一旦停用，Vue 会把 DOM 移入内存容器并触发其断开回调；KeepAlive 只能保住外层 Vue 包装组件状态，保不住聊天内部草稿/滚动位置。只有 DOM 持续连接在文档中（仅用 `display: none`/`v-show` 隐藏）才不会触发断开。
- `ChatProtocolAdapter` 提供 `loadState(sessionID)`、`loadHistory(input)`、`subscribeEvents({ sessionID, afterSequence, signal, onGap })`；Runtime 代理允许 `/api/nexum/session/{sessionId}/state` 与 `/events`（受各桥接白名单与归属校验保护），浏览器不允许直接访问 Runtime 管理端点 `/api/nexum/session` 列表。
- 权限中心 `ApiAuthorizationManager` 对所有 `/api/v1/**` 默认 fail-closed；`ApiAuthorizationPolicyRegistry` 中 `menuPermissionCodes` 为集合时按 `anyMatch` 判断，超管 `ROLE_PLATFORM-ADMIN` 直接放行。未注册策略的路径一律拒绝。
- 后端已有 `TraceIdFilter`（MDC `traceId`）、`RequestAuditFilter`（统一 INFO 请求入口审计）和 Actuator `loggers` 暴露（支持 DEBUG 热开）；Controller 不重复写请求审计日志。
- 原生 `<KeepAlive>` 仅在 `<SessionFocusChatView>` 外层缓存 Vue 组件包装器（adapter、加载状态、已解析目标元数据），聊天内层断开后的恢复由 `nexum-ai` 自身的 `loadHistory` + `loadState` + `afterSequence` 快照恢复完成。

## Goals / Non-Goals

**Goals:**

- 后端一次有界查询同时给出项目会话与快速会话的真实运行/待处理/完成状态，最多 10 条/页且 `size <= 10`，严格按当前平台与主体归属隔离，不暴露其他用户私有数据。
- 跨页面常驻小卡片和原生会话抽屉同组靠右联动；抽屉内 100% 使用现有 `<AgentChatSurface>`，无自定义聊天 DOM/CSS 结构。
- 最近 2 个聊天视图真正零销毁（草稿、滚动、流式订阅不中断），最多缓存 N 个视图（默认 10，可配 2–20），且任何时刻同一目标最多只有一份连接在文档中的交互式 `<nexum-chat>`。
- 使用 `nexum-ai` 进度订阅增强实时进展，同时把全局持续 SSE 数限制在 ≤4 条，保证浏览器 HTTP/1.1 同源连接池（约 6 条）至少留出 2 条给普通 API 请求。
- 文件树可折叠、单链合并、缩进封顶、二进制标识不挤压换行，保持现有 API 文件契约与删除/新建/上传安全边界。

**Non-Goals:**

- 不修改 `nexum-ai` 包源码或新增依赖，不实现跨会话合并 SSE 的后端推送通道（用非阻塞并发拉取 + 前端有预算订阅即可满足）。
- 不终止、不归档、不 Fork 被监控会话；不在小卡片提供批量删除等破坏性操作。
- 不改动 `PlatformSettingsPage` 的服务端实例参数模型，不做跨设备同步的 UI 偏好。
- 不重写工作台页和会话模式页的整体布局；只为共享自动命名等小逻辑抽取公共函数，保持原页面行为不变。

## Decisions

### 1. 后端接口契约与资源路径

- 路由：`GET /api/v1/session-monitors`（名词复数，符合 REST 规范，无动词；Controller 为 `SessionMonitorController`，映射到模块文档 `apis/session-management.md`）。
- 查询参数：`page`（默认 `0`，`@Min(0)`，0 起始与现有 `ConversationSessionController` 一致）与 `size`（默认 `10`，`@Min(1) @Max(10)`），全部走 query params，GET 无请求体。参数越界由 Bean Validation 返回 `400` 统一 `errorCode/message/traceId` 错误体。
- 响应：`ApiResponse<SessionMonitorPageResponse>`。`SessionMonitorPageResponse` 字段为 `items`、`page`、`pageSize`、`hasNext`；`hasNext` 表示在有界候选池内是否还有下一页（不伪造全表总数），调用方只需固定读取 `page=0&size=10`。
- `SessionMonitorItemResponse` 字段：
  - `key: string`（`workspace:<workspaceId>` 或 `quick:<quickSessionId>`，全局稳定唯一）；
  - `kind: "WORKSPACE" | "QUICK"`（枚举 `SessionMonitorKind`）；
  - `projectId: UUID | null`（仅 `WORKSPACE` 非空）；
  - `workspaceId: UUID | null`（仅 `WORKSPACE` 非空；快速会话绝不把临时工作区 ID 放进该字段，避免前端误走工作区桥接）；
  - `conversationSessionId: UUID | null`（仅 `QUICK` 非空，即快速会话平台 `id`）；
  - `title: string`（工作区名或快速会话标题，非空字符串）；
  - `status: "WAITING_APPROVAL" | "WAITING_QUESTION" | "RUNNING" | "FAILED" | "COMPLETED" | "CANCELLED" | "IDLE"`（`SessionMonitorStatus`）；
  - `progressText: string`（非 null，服务端截断到 ≤120 字符；来源优先级：待审批 `action/resource` 摘要 → 待回答问题摘要 → 活动 Goal `progress` → 运行/完成/失败/空闲固定文案）；
  - `pendingCount: int`（权限 + 提问待处理总数，≥0）；
  - `taskStartedAt: Instant | null`（来自 `state.task.taskStartedAt`）；
  - `updatedAt: Instant`（DB 最近活动与快照时间取较晚者）；
  - `lastSequence: long`（来自 `state.lastSequence`，≥0）；
  - `stale: boolean`（该状态来自过期快照降级时为 `true`）。

### 2. 权限策略与批量候选 SQL（零 N+1）

- `ApiAuthorizationPolicyRegistry` 增加 `HttpMethod.GET` 的 `/api/v1/session-monitors` 策略：`new ApiAuthorizationPolicy(HttpMethod.GET, "/api/v1/session-monitors", Set.of(MenuPermissionCatalog.SESSIONS, MenuPermissionCatalog.PROJECTS), Set.of())`（`menuPermissionCodes` 为两元素集合时 `anyMatch` 生效）。
- 数据层只做 2 次参数化 JPQL 批量查询（不用循环访问 DB）：
  - `SessionBindingRepository.findMonitorCandidates(...)`：JPQL 构造器表达式 `WorkspaceMonitorCandidate(workspaceId, projectId, name, runtimeSessionId, updatedAt)`，关联 `WorkspaceConfiguration w on w.id = b.workspaceId` 与 `ProjectConfiguration p on p.id = w.projectId`（项目既有 JPQL 关联写法），条件包含 `b.platformId/w.platformId/p.platformId = :platformId`、`b.status = ACTIVE`、`w.archived = false`、`p.archived = false`、`p.deleted = false`、`(:platformWide = true or p.ownerId = :actorId)`，按 `b.updatedAt desc, b.id desc` 排序，传 `PageRequest.of(0, CANDIDATE_LIMIT_PER_SOURCE)`（`CANDIDATE_LIMIT_PER_SOURCE = 16`，生成 SQL `LIMIT 16`）。`platformWide = actor.isPlatformAdmin()`。
  - `ConversationSessionRepository.findMonitorCandidates(...)`：构造器返回 `QuickMonitorCandidate(id, title, runtimeSessionId, lastMessageAt, updatedAt)`，条件 `platformId` + `status = ConversationSessionStatus.ACTIVE` + `(:platformWide = true or s.ownerId = :actorId)`（`platformWide` 传 `actor.isPlatformAdmin()`，与 `ConversationSessionService` 管理员平台视图一致），按 `coalesce(s.lastMessageAt, s.updatedAt) desc, s.id desc` 排序，`PageRequest.of(0, 16)`。
- 内存将两个记录列表合并为统一 `SessionMonitorCandidate`（携带已解析的真实 Runtime ID 供服务端查 `/state`，以及显式 `projectId/workspaceId/conversationSessionId` 可空归属字段），按 `updatedAt` 倒序截取最多 `MAX_CANDIDATES = 32` 条。

### 3. 非阻塞下游状态网关、并发/超时边界与缓存降级

- `SessionMonitorStateGateway` 接口：方法 `fetchState(String runtimeSessionId)` 返回 `CompletableFuture<RuntimeMonitorSnapshot>`（`RuntimeMonitorSnapshot` 含非空规范化字段：`sessionStatus` 字符串、`pendingCount`、`permissionActionSummary` 非空字符串、`questionSummary` 非空字符串、`goalProgress` 非空字符串、`taskStatus` 非空字符串、`taskStartedAt` 可空 `Instant`、`lastSequence` long；拉取失败/超时/非 2xx 时以 `RuntimeMonitorFetchException` 异常完成该 future，绝不正常完成返回 null）。`SessionMonitorCandidateQuery(platformId, actorId, platformWide)` 为仓库查询参数 record（`@Param("filter")` + `Pageable` 2 参数，JPQL 用 SpEL `:#{#filter.field}`，由 H2 `SessionMonitorRepositoryTest` 实测）。`RuntimeMonitorSnapshot` 的 `sessionStatus` 保存 Runtime 原始字符串（`running`/`idle`/`completed`/`failed`/`cancelled`），由 Service 统一映射为 `SessionMonitorStatus` 枚举。
- 实现 `HttpSessionMonitorStateGateway` 使用 Java `HttpClient.sendAsync(request, BodyHandlers.ofString())`（非阻塞事件循环客户端，工作线程不执行同步阻塞 HTTP）：
  - `HttpClient` 连接超时 `CONNECT_TIMEOUT_MS = 800`；`HttpRequest.timeout(REQUEST_TIMEOUT_MS = 1200)` 作为响应/读取超时；返回 future 链 `orTimeout(OVERALL_CALL_TIMEOUT_MS = 1400, MILLISECONDS)` 作为整体超时边界。
  - 专用隔离 `Semaphore` 信号量 `bulkhead`（许可数 `MAX_CONCURRENT_RUNTIME_CALLS = 8`）限制并发在途请求数；提交前 `tryAcquire()`，未获得许可立即返回已完成失败 future（调用方走缓存降级），完成后在 `whenComplete` 中释放许可。这提供异步事件循环客户端的等价并发上限证据，无需业务阻塞线程池，不占用 Tomcat 请求线程池。
  - 服务调用线程通过 `CompletableFuture.allOf(...).get(OVERALL_BATCH_TIMEOUT_MS = 1800, MILLISECONDS)` 一次性等待本批全部有界结果（总等待 ≤1.8s，绝不逐个 future 串行 `get`）；捕获 `InterruptedException`（恢复中断标志并按整批超时降级）、`TimeoutException`、`ExecutionException`（特定异常，不捕获泛化 `Exception`/`Throwable`）。
- **循环远程/异步批调用豁免说明（按 `code-review-spec` §3.7 豁免条款记录）**：对 ≤32 个候选的 `CompletableFuture` 批量映射属于受限并发批处理而非串行阻塞循环。`backend-reliability-guidelines` 的 External services / Performance / Concurrency 维度判定依据：非阻塞 `sendAsync`、信号量并发上限 8、连接/请求/整体三重超时、候选数硬上限 32、批量总超时 1.8s、短 TTL 缓存与单飞重载、单项失败降级不影响整批。满足可靠性要求，豁免生效并在此留档。
- **TTL 缓存与单飞防击穿**：`SessionMonitorSnapshotCache` 使用容量上限 `MAX_CACHE_ENTRIES = 256` 的访问顺序 `LinkedHashMap`（`synchronized` 方法保护，超限按插入最旧淘汰），缓存键为 `platformId:actorId:platformWide:page:size`（包含租户与主体，绝不跨用户共享结果）。TTL `2.5s` 加 `0–400ms` 随机抖动避免多标签页同步回源。对缓存键维护 `inFlight` 单飞表（`ConcurrentHashMap`），同一键并发请求共享同一个重载 future，重载完成后移除。
- 另维护有界 `lastKnownByTarget` 快照缓存（上限 256 条）保存每个 `monitorKey` 最近一次成功解析的 `RuntimeMonitorSnapshot`：当某目标本次拉取失败/超时时，若存在历史快照则以 `stale=true` 复用并排在活跃候选之后；无历史快照的失败候选直接跳过，避免大量未知空闲候选挤占前 10 个活跃名额。Runtime 整体不可用且无任何可用结果时仍返回 `200`（`items` 为空、`hasNext=false`）而不是 `503`，让小卡片在后台静默退避而不打断用户工作；认证/权限/参数错误仍返回标准 `401/403/400`。
- **状态映射**：`pendingPermissions.length > 0` → `WAITING_APPROVAL`；否则 `pendingQuestions.length > 0` → `WAITING_QUESTION`；否则 `session.status == "running"` 或 `task.status == "running"` → `RUNNING`；`session.status` 为 `failed`/`completed`/`cancelled` 分别映射同名终态；其余映射 `IDLE`。排序权重依次为 `WAITING_APPROVAL(0)`、`WAITING_QUESTION(1)`、`RUNNING(2)`、`FAILED(3)`、`COMPLETED(4)`、`CANCELLED(4)`、`IDLE(5)`，同权重按 `updatedAt` 倒序、`key` 字典序。切片 `subList(from, to)` 计算当前 `page` 与 `hasNext`。
- **日志与 MDC**：
  - 网关发起时记录 DEBUG `[会话监控] 下游状态请求开始 method=GET runtimeSessionId={} startTime={}`（仅 DEBUG，受 Actuator `loggers` 热开）。
  - `sendAsync` 回调会运行在 HttpClient 事件循环线程上：用 `MdcScope.run(Map<String,String> mdcSnapshot, Runnable)`（静态工具方法捕获提交线程 `MDC.getCopyOfContextMap()`，执行前 `MDC.setContextMap`，`finally MDC.clear()`）包装所有 `.whenComplete` / 日志回调，杜绝异步回调丢失或串用 `traceId`。正常非慢响应（状态 2xx 且耗时 `<800ms`）在 MDC 包装内打 DEBUG 结束日志（含状态码、`startTime`、`endTime`、`durationMs`）。
  - 超时、非 2xx、异常不在每个 future 回调里刷 WARN，而是返回带失败分类与原始 cause 的结果；Service 在批次汇总完成后（当前线程，MDC 完整）若有失败/超时则只打 **1 条**汇总 WARN：`[会话监控] 下游状态部分降级 total={} failed={} timeout={} reusedStale={} durationMs={}` 并把本批首个异常对象作为最后一个参数传入保留堆栈。Controller 零日志，由 `RequestAuditFilter` 统一记录入口审计。

### 4. 前端模块划分与组件契约

新建目录 `frontend/src/modules/session-focus/`（每个文件 ≤350 行，方法 ≤20 行，方法/函数写多行中文 JSDoc 含 `@param`/`@returns`/`@author`/`@date`，新类/类型块写完整注释；`@author` 取项目主导值 `lvdaxianer@yeah.net`，`@date` 为 `2026-12-26`）：

- `types.ts`：与后端响应一致的 `SessionMonitorItem`、`SessionMonitorKind`、`SessionMonitorStatus`、`SessionTarget`（`{ key, kind, workspaceId?, conversationSessionId?, projectId? }`），以及 `parseFocusTarget(value: string | null)` / `formatFocusTarget(target)` 纯函数（严格校验 `workspace:<UUID>` 与 `quick:<UUID>` 格式，不合法返回 `undefined`，绝不直接信任路由字符串）。
- `api.ts`：`listSessionMonitors(page = 0, size = 10, signal?: AbortSignal): Promise<SessionMonitorPage>`，经 `apiClient.get` 请求 `/session-monitors`（与项目其他模块一致走统一解包和 token 刷新），并传入 `skipGlobalLoading: true`：为此在 `ApiClient` 的 `ApiRequest` 中新增可选 `skipGlobalLoading`（默认 false 不改变任何现有调用），后台 5s 轮询与 Hub 后台绑定解析均静默执行，避免周期性触发顶部全局 Loading 条闪烁。Mock 模式下由独立 `src/mock/handlers/session-monitor.handlers.ts`（在 `core.handlers` 汇总 1 行引入）提供跨来源演示分页。
- `cache-preference.ts`：localStorage 键 `nexum.sessionFocus.cacheLimit` 与 `nexum.sessionFocus.cardCollapsed`，暴露响应式 `chatCacheLimit`（默认 `10`，合法范围 `2–20`，非法值回退 `10`）、`setChatCacheLimit(value)`（取整并夹紧到 2–20，写 localStorage，立即通知缓存宿主按 LRU 淘汰）以及小卡片收起偏好读写。配置 UI 放在 `AppHeader.vue` 用户菜单弹层内的「界面偏好」分组：`ElInputNumber`（`:min="2" :max="20"`）即时生效并给出本地已保存提示。不放 `PlatformSettingsPage`（该页为管理员专属服务端实例配置，会整体 PUT 到后端）。
- `monitor.store.ts`（`useSessionMonitorStore`）：
  - 状态：`items`（`shallowRef<MonitorRow[]>`）、`refreshing`、`lastSyncedAt`、`errorMessage`、`cardCollapsed`、`drawerOpen`、`activeTargetKey`；`pendingCountByKey` 等派生值。
  - 固定轮询参数 `page=0, size=10`；轮询间隔 `POLL_INTERVAL_MS = 5000`（使用可注入 `setTimeout`/`clearTimeout` 调度器便于单测假时钟验证）；`document.visibilityState === 'hidden'` 时暂停计时器，恢复 `visible` 立即触发一次；`reset()` 在登出/用户变更时清理定时器、事件订阅和列表。
  - 合并规则：`mergeMonitorRows(current, incoming)` 以 `key` 比较所有展示字段，未变化的行复用旧对象引用，变化的行仅替换对应项，绝不因轮询整体替换未变行对象或触发整表 `v-if loading` 卸载。请求序号 `requestSerial` 忽略过期响应。失败保留旧 `items`，`errorMessage` 写入小卡片右上角小图标 tooltip（aria-live `polite` 提示），连续失败退避 `min(5000 * 2^failCount, 30000)`。
- `progress-hub.ts`（`createSessionProgressHub`）：
  - 纯 TS 调度器，依赖注入 `subscribe(adapter, input)` 与定时器，负责全局 SSE 预算 `MAX_LIVE_SSE = 4`。
  - 当前抽屉打开的聊天 adapter 由 `wrapChatAdapterWithMonitorTap(adapter, key, hub)` 包装：在 `subscribeEvents` 的 `AsyncIterable` 外层做 `for await` 转发（同时把事件喂给 `hub.ingest(key, event)` 和下游 ChatSurface 消费者），所以当前聊天已有的那条流直接驱动小卡片更新，不另开 SSE。
  - 热缓存常驻 `<nexum-chat>` 在文档中时每份内部订阅占 1 条 SSE。`hotTargetKeys` 上限固定 `HOT_CACHE_SIZE = 2`（包含当前打开的会话时最多 2 条聊天内部流）；hub 后台 `subscribeEvents` 可用额度为 `max(0, MAX_LIVE_SSE - 1 - connectedHiddenHotCount)` 或统一按 `max(0, MAX_LIVE_SSE - connectedChatCount)` 动态计算（`connectedChatCount` = 当前 `hotTargetKeys` 数量，抽屉关闭时热槽仍连接故同样计入；关闭所有热槽时不应提前释放——热槽常驻 2 个即占 2 条）。额度优先分给非热槽的 `RUNNING` 状态后台会话（待审批会话不需要额外流，因为审批操作已由轮询与交互更新）。额度收缩时按最低优先级 `AbortController.abort()` 停止后台流；`AbortError` 视为正常关闭不报错。
  - 后台流按事件 `afterSequence` 游标续订（`eventSequences` Map 记录每会话最后 sequence，重连传 `afterSequence`；`onGap` 回调触发一次 `loadState` 快照更新并返回新游标状态）。从事件中提取进度：
    - `tool.request`：`正在执行 ${toolName}`（或 bash 命令摘要截断 ≤80 字）；
    - `run.started` / `assistant.text`：更新运行态与最近文本摘要；
    - `run.settled`（按 `data.result` completed/failed/cancelled）及 `run.completed`/`session.completed`/`run.failed`/`session.failed`/`run.timeout`：映射终态并停止该后台流（终态结果已由小卡片保留，轮询继续核对）；
    - `permission.requested`：标记 `WAITING_APPROVAL`、`pendingCount+1`，并触发一次立即快照刷新对齐真实待办；
    - `question.request`：同理标记 `WAITING_QUESTION`。
  - `disposed` 后所有迭代器、计时器与 `AbortController` 全部清理。

### 5. 两类会话目标解析与原生 `<AgentChatSurface>` 复用

`SessionFocusChatView.vue`（`defineOptions({ name: 'SessionFocusChatView' })`）**只接收一个稳定标识 prop**：`targetKey: string`（符合前端硬规则：父子组件只传稳定标识，接收方通过数据访问层解析数据，不接收大对象实体）。内部通过 `parseFocusTarget` 解析 `targetKey` 并调用共享加载器 `chat-session-loader.ts`：

- `resolveWorkspaceTarget(workspaceId)`：
  1. 并行请求 `getSessionBindingRequest(workspaceId)`（若需要工作区名先从 `useWorkspaceStore` 取或按现有加载工作区），检查 `binding.status !== 'ARCHIVED'`（归档时返回只读状态，与原工作台一致，不挂载可写聊天；原工作台归档时显示恢复按钮——抽屉内提供与 `SessionWorkbenchPage` 一致的恢复按钮调用 `restoreSessionRequest` 后重载）；
  2. `syncWorkspacePersonalSkillsRequest(workspaceId)` 成功后才放行 adapter（与工作台前置门槛一致）；
  3. `adapter = withChatCompletionNotification(createSessionNexumAdapter(workspaceId), { title: () => title })`，再用 `tap` 包装接入监控 hub；
  4. `<AgentChatSurface :key="binding.sessionId" :session-id="binding.sessionId" :adapter="adapter" :title="title" />`（`show-header` 默认 false）；
  5. 仓库源准备复用 `source-preparation.ts` 已导出的纯函数（`ensureSourcePreparation`、`readSourcePreparation`、`reconcileSourcePreparationFromFiles` + `getCodingWorkspace`、`sendStoredSourcePreparation`）在无并发页面加载冲突时处理首次待发送源准备；若当前路由 `session-workbench`/`project-session-workbench` 的 `workspaceId` 相同则抽屉不重复打开（走单实例规则）。
- `resolveQuickTarget(conversationSessionId)`：
  1. `useSessionStore().getSessionById(id) ?? await getQuickSessionRequest(id)`；`status === 'ARCHIVED'` 时展示与 `SessionChatPane` 相同的只读状态与「前往会话页恢复」入口（不直接在工作台抽屉做归档变更，保持简单可预期）；
  2. `await sessionStore.syncPersonalSkills(id)`（原 `SessionModePage.prepareSession` 前置逻辑）；
  3. `createQuickSessionNexumAdapter(id)` + `withChatCompletionNotification` + 共享 `withQuickSessionAutoTitle`；
  4. `<AgentChatSurface :key="session.id" :session-id="session.id" :adapter="adapter" :title="session.title" />`。
- **公共逻辑抽取**：将 `SessionChatPane.vue` 内的 `withAutoTitle` 移到 `frontend/src/modules/session/api.ts`（或 `modules/session/quick-session-adapter.ts` 新小文件，≤120 行），导出 `withQuickSessionAutoTitle(sessionId, current, source)`，原 `SessionChatPane.vue` 改为调用它并复用 `sessionStore.getSessionById` 最新标题判断，消除重复实现；既有 `SessionChatPane.spec.ts` 全量回归验证。
- **个人 Skill 同步失败**：显示局部错误状态与「重试」按钮（与现有页面文案一致），不挂载聊天、不静默降级绕过同步。
- **抽屉加载/错误态**：首次打开 300ms 内不闪 spinner，超过后显示骨架行或局部 `role="status"` 加载；加载失败保留抽屉和重试按钮；抽屉关闭期间再次打开若对应热槽实例已存在，直接显示原实例不触发重新加载（`SessionFocusChatView` 在 `onActivated` 时**不重置**已就绪 adapter，只有目标 key 改变或显式点击「重连」才重载）。

### 6. 组件库检索证据（自定义抽屉外壳的必要性）

按前端硬门禁先检索项目组件库与现有封装：

- 项目组件库为 `element-plus ^2.14.9`，提供 `ElDrawer`；项目自有 `frontend/src/components/feedback/AppDrawer.vue`。
- `ElDrawer` 基于全视口 fixed 定位的 `.el-overlay`（含自带 transform 过渡与尺寸样式），其布局根是视口覆盖层而非外部 flex 容器子项；即便设置 `:modal="false"`，抽屉仍相对全屏覆盖层固定定位，无法与「右下角小卡片」在同一个普通 flex 行容器里相邻排列并共享外部位移联动。`AppDrawer.vue` 同样写死 `position: fixed; right: 0; top: 0; bottom: 0` 且自带 scrim 与 `aria-modal="true"`，不支持非模态外置联动 dock。
- 若强改 `.el-overlay`/`.el-drawer` 的全局定位与负外边距，需要覆盖 Element Plus 私有结构与内联动画，容易在升级和多层抽屉叠加时破坏键盘/层级行为。
- 因此外壳采用轻量自定义 `<aside role="dialog" aria-modal="false" aria-label="...">`（非模态、不锁 body 滚动、不加遮罩），按钮/输入数字/Tooltip 等基础交互控件一律使用 Element Plus `ElButton`、`ElTooltip`、`ElInputNumber`；聊天主体 100% 复用项目已有封装 `AgentChatSurface`。外壳 ESC 处理：监听冒泡后的 `keydown`，若 `event.defaultPrevented` 为真（内层弹层/组件已消费）则忽略；否则关闭抽屉并把焦点还给触发的小卡片行。关闭按钮 `aria-label` 完整，打开时初始聚焦抽屉标题/关闭按钮，非模态不做焦点陷阱。

### 7. 同组靠右 dock 几何与联动动画

外壳组件 `SessionFocusDock.vue` 挂在 `PlatformLayout.vue` 的 `.platform-layout` 内（`RouterView` 之外），并包含小卡片 `SessionFocusMiniCard.vue` 与抽屉 `<aside>`：

- 容器：`.focus-dock { position: fixed; top: 16px; right: 16px; bottom: 16px; z-index: 2000; display: flex; justify-content: flex-end; align-items: stretch; pointer-events: none; --drawer-w: min(640px, 90vw); }`，直接子元素恢复 `pointer-events: auto`。
- 小卡片：`flex: 0 0 300px; width: 300px; align-self: flex-end;`，收起态宽 `220px`（仅标题条）。
- 抽屉（`<aside>` 常驻 DOM，`visibility` 控制可见性而非 `v-if`）：
  - 默认关闭态：`flex: 0 0 var(--drawer-w); margin-left: 0; margin-right: calc(-1 * var(--drawer-w)); transform: translateX(16px); visibility: hidden; transition: transform 220ms ease, margin-left 220ms ease, margin-right 220ms ease, visibility 0s linear 220ms;`
  - 打开态 `.is-open`：`margin-left: 12px; margin-right: 0; transform: translateX(0); visibility: visible; transition-delay: 0s;`
- 几何结果（视口宽 `V`）：关闭时 flex 子项总占位为卡片宽 `C=300`，抽屉 border-box 起点在 `V-16`，叠加 `translateX(16px)` 后抽屉左缘恰好在 `V`（视口右缘外），小卡片右缘在 `V-16`；打开时抽屉布局左缘在 `V-16-W`、视觉位移 0，小卡片右缘在 `V-16-12-W`。以 `p∈[0,1]` 同进度插值时，任意帧两元素间距为 `16(1-p)+12p ∈ [12,16]` px，数学上保证零交叉。已在 Chromium 逐帧实测验证。
- 窄屏保护：计算 `window.innerWidth < 1040` 且抽屉打开时，小卡片强制进入临时收起态（仅显示 38px 标题细条或临时隐藏，不修改用户记忆的 `cardCollapsed` 偏好），窗口变宽或抽屉关闭后恢复。
- `prefers-reduced-motion: reduce` 时关闭过渡动画直接到位。
- **z-index 与已有抽屉/编辑器兼容**：工作区编辑器抽屉 `WORKSPACE_DRAWER_Z_INDEX = 3200`，Element Plus 弹层自动递增通常 >2000；聚焦 dock `z-index` 默认 `1900`（或读取 `--z-focus-dock`），避免盖住全屏编辑器抽屉（3200）与 Element Plus 对话框（3000+）。当全屏编辑器打开且小卡片在其下方时自然不可点；抽屉聊天仍在后台运行，关掉编辑器即可见。

### 8. 热缓存与 KeepAlive 温缓存互斥调度

缓存状态由纯 TS 管理函数与 `SessionFocusChatHost.vue` 渲染配合，规则完全确定：

- **热槽集合 `hotTargetKeys`**（最多 `HOT_CACHE_SIZE = 2`）：
  - 前 2 个首次打开的会话自动进入热槽；热槽满（2 个）后，后续新打开的会话不自动挤掉热槽，而是进入温缓存槽。
  - 抽屉顶栏提供小图标按钮 `固定到热缓存 / 移出热缓存`（`aria-pressed` 表示当前目标是否在热槽）：固定时把当前目标移到 `hotTargetKeys` 队首并裁掉最旧热尾到 2 个；移出时从热列表删除，当前打开目标随即转入温缓存槽。用户由此自主决定哪两个会话享有零销毁常驻。
- **热槽渲染**：`SessionFocusChatHost` 在常驻抽屉 DOM 内用 `v-for="key in hotTargetKeys"` 渲染 `<SessionFocusChatView :key="key" :target-key="key" v-show="drawerOpen && activeTargetKey === key" />`。外层抽屉关闭仅切 CSS `visibility`，热槽 DOM 持续连接，故热槽内的 `<nexum-chat>` 永不触发 `disconnectedCallback`；切到别的目标只改 `v-show`，草稿、滚动位置和内部订阅原样保留。
- **温缓存槽 `activeWarmKey`**：
  - 纯函数 `resolveActiveWarmKey(isDrawerOpen, activeTargetKey, hotTargetKeys)` 返回 `activeTargetKey`（当 `isDrawerOpen` 为真、目标非空且不在 `hotTargetKeys` 中）或 `null`（抽屉关闭、无活动目标、或活动目标已在热槽中）。
  - 模板只渲染一份温槽组件：`<KeepAlive :max="warmKeepAliveMax" :include="['SessionFocusChatView']"><SessionFocusChatView v-if="activeWarmKey" :key="activeWarmKey" :target-key="activeWarmKey" /></KeepAlive>`，其中 `warmKeepAliveMax = max(1, chatCacheLimit - hotTargetKeys.length)`。
  - 每次在温目标之间切换都会改变 `activeWarmKey`，KeepAlive 把旧包装器按 `key` 缓存并在再次选中时复用（外层 `adapter` 与元数据不重载；内部 `<nexum-chat>` 重连后走快照 + `afterSequence` 恢复），`max` 对缓存包装器数做真实 LRU 裁剪。`chatCacheLimit` 调小时 `warmKeepAliveMax` 同步变小；热槽数受 `min(HOT_CACHE_SIZE, chatCacheLimit)` 约束（`chatCacheLimit` 最小为 2，热槽始终可容纳 2 个）。
- **同目标单实例互斥不变量**：任意 key 同一时刻只由热树渲染、由温树渲染或均不渲染三者之一；热树与温树的活跃条件经上述纯函数严格互斥。KeepAlive 非激活缓存的 DOM 已被 Vue 移出文档且 `<nexum-chat>` 已清空，不构成第二份连接中的聊天实例。单测与组件测试验证连续开关/切换/固定/调小上限后：热键与 `activeWarmKey` 交集为空、热槽数 ≤2、KeepAlive `max` ≤ `chatCacheLimit`、连接中的同 key `<nexum-chat>` 数量不超过 1。

### 9. 路由 `focusSession` 与单实例规则

- URL 参数名 `focusSession`，格式 `workspace:<workspaceId>` 或 `quick:<conversationSessionId>`（ID 段使用安全标识正则 `^[A-Za-z0-9][A-Za-z0-9_-]{0,127}$`，兼容真实 UUID 与 mock 数据中的 slug ID，严格拒绝斜杠、空格、问号与尖括号）。
- 打开：若当前 query 已有该值则不重复 push；否则 `router.push({ query: { ...route.query, focusSession: value } })`。`PlatformLayout` / `SessionFocusDock` 监听 `route.query.focusSession`：
  - 有效值出现 -> `openTarget(parsed)`（不再次触发 router.push 形成循环）；
  - 参数被移除（后退或外部导航清掉）-> 本地 `closeDrawerFromRoute()`（`router.replace` 仅在本地主动关闭时用于把无 query 的地址规范化？本地关闭用 `router.back()` 当上次由本 dock push 打开，否则 `router.replace` 移除 `focusSession`，确保后退行为可预期且不会跳出应用历史）。
- 关闭时若 URL 存在 `focusSession`：记录 `openedByPush` 标记，若由本 dock 的 push 打开则 `router.back()`（用户浏览器前进可重新打开）；若刷新页面直接带 `focusSession` 进入（非本次 push）则 `router.replace` 移除该 query。避免 `back` 跳出站点：维护本次会话内 `pushedFocusCount > 0` 才调用 `router.back()`。
- 单实例规则：
  - 当前路由为 `session-workbench`/`project-session-workbench` 且 `String(route.params.id) === workspaceId`：点击该工作区监控项时不开抽屉，关闭已开抽屉并用 `document.querySelector('.chat-column .agent-chat-surface')?.scrollIntoView(...)` + 聚焦聊天输入框提示（`ElMessage` 或轻提示「当前已在该会话工作台」）；工作台聊天实例始终保留唯一。
  - 当前路由为 `sessions`/`session-archive` 且 `String(route.query.session) === conversationSessionId`：同样聚焦 `/sessions` 右列现有聊天，不重复挂载。
  - 其他情况正常打开抽屉。

### 10. 文件树重构方案（纯函数模型 + 轻量递归组件）

在 `frontend/src/modules/coding/utils/`（若目录不存在则建于 `modules/coding/components/` 同级 `tree-model.ts`）新增纯函数模块 `file-tree-view.ts`（无副作用，便于单元测试）：

- 类型 `FileTreeViewNode`（继承基础字段 + `displayName: string`、`mergePaths?: string[]`、不修改原 store 实体；保留原 `path`、`id`、`children`、`kind`）。`buildCompactFileTree(nodes: FileTreeNode[]): FileTreeViewNode[]`：
  - 递归处理每个节点子树；
  - 当节点 `kind === 'folder'` 且 `node.children.length === 1 && node.children[0].kind === 'folder'` 时循环向下合并，`labelParts.push(child.name)`，最终 `displayName = labelParts.join(' / ')`，`path = deepest.path`，`id = deepest.id`（保持 key 稳定对应真实目录），`depth` 只计一次可见层级（子节点 `depth + 1`）；
  - 非合并目录 `displayName = node.name`；
  - 纯函数不修改 Pinia store 里的 `fileTree` 原数据（只读快照生成新视图节点）。
- 展开状态在 `WorkspaceFileTree.vue` 管理：
  - `expandedPaths = ref<Set<string>>(loadStoredExpanded(workspaceId))`（localStorage 键 `nexum.fileTree.expanded.${workspaceId}`，JSON 字符串数组，读取时校验数组且元素为字符串、总数上限如 500 防畸形膨胀）；每次手动 toggle 写回 localStorage。
  - `defaultExpandedPaths(nodes)`：默认展开 `depth === 0` 的根级文件夹路径（一层），不展开更深目录。
  - `visibleExpandedPaths = computed(() => searchQuery.trim() ? collectAllFolderPaths(filteredViewTree.value) : expandedPaths.value)` —— 搜索期间临时展开所有匹配分支，不写入 `expandedPaths`，清空搜索自然恢复原记忆（无额外恢复代码）。
  - 监听 `activeFileId`（`watch` immediate）：查找活动文件的祖先目录路径并加入 `expandedPaths`（存在新增时才更新 localStorage，避免每次激活重复写盘）。
  - 「全部收起」按钮（在文件计数旁的小文字按钮，`ElButton link size="small"`）：清空 `expandedPaths` 并写空数组到 localStorage；根级文件夹行本身仍可见（全部收起后只显示根级目录行）。与规格对齐：spec 场景「所有非根级目录收起，展开状态记忆同步清空」；默认根级展开一层的措辞统一为「根级目录行默认可见且收起，仅顶层目录直接可见；激活文件自动展开祖先」——为消除规格歧义，**实现与 spec 对齐为**：默认 `expandedPaths` 初始为空集（所有目录收起，只显示顶层根目录如 `git`、`artifacts` 两行，最干净）；「全部收起」也恢复空集。同步修正 spec 中两处「默认仅展开根级目录一层」表述为「默认仅显示根级目录行（目录初始收起）」，保持 spec 与实现完全一致。
- 渲染与点击交互（`FileTreeNode.vue` 改为递归视图节点）：
  - props 仅传稳定必要数据（`node: FileTreeViewNode` 为视图树节点而非 store 实体、`depth: number`、`activeFileId: string`、`expandedPaths: Set<string>`）——该规则针对跨业务实体大对象传递，文件树递归节点是组件内部纯视图数据可接受；为减小响应式深度开销，也可只传 `path` 并由父级 provide/inject 视图 Map 解析（`provide('fileTreeViewMap', Map<string, FileTreeViewNode>)` + props `nodePath: string`、`depth: number`），更符合「传稳定标识」精神且避免深层递归 props 序列化。采用 `nodePath` + `inject` 查找视图节点方式，props 只传 `nodePath: string`、`depth: number`、`activeFileId: string`（最小契约）。
  - 文件夹行 `button`（或 `div role="button" tabindex="0"`）点击调用 emit `toggle`（携带真实 `node.path`）；箭头图标旋转 `›`（收起）/`⌄`（展开）CSS 类；`aria-expanded` 绑定真实布尔值；`<ul v-if="isExpanded && childPaths.length" class="tree-children" role="group">` 渲染子节点路径列表。
  - 合并目录右键菜单与删除均携带视图节点完整 `node.path`；合并目录的删除按钮需要显式提示确认路径（既有 `requestDelete` 已用 `node.path` 确认和删除，注意：如果传入视图合并节点 `name` 变成合并字符串而删除 API 只需要 `path`/`id`，`requestDelete` 传入真实对象 `{ id: node.id, name: lastSegment, path: node.path, kind: 'folder' }`，避免把合并显示名误传给删除请求体）。查看 `coding.store.deleteNode` 只使用 `id` 与 `path`（前文 grep 178–182 行确认只用 `id` 和 `path`），API `deleteWorkspaceFile(wsId, node.path)` —— 真实 `path` 正确即安全。
  - 键盘：目录行支持 `Enter`/`Space` 切换展开，`ArrowRight` 展开、`ArrowLeft` 收起（可选简单支持 Enter/Space + 原生 button 键盘行为即可满足核心可用性）。
- 行样式修复：
  - 去掉嵌套 `<ul>` 的 `padding-left`（设 `padding-left: 0`），`.tree-row` 使用 `:style="{ paddingLeft: rowPaddingLeft }"`，`rowPaddingLeft = `${Math.min(props.depth, MAX_INDENT_DEPTH) * INDENT_STEP_PX + BASE_PADDING_PX}px``（常量 `MAX_INDENT_DEPTH = 5`、`INDENT_STEP_PX = 12`、`BASE_PADDING_PX = 8`）。
  - `.tree-row` `display:flex; align-items:center; gap:6px; min-height:30px; width:100%`；`.tree-row__name { flex: 1 1 auto; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }`；`.tree-row__icon`、`.tree-row__dirty`、`.tree-row__delete` 全部 `flex: 0 0 auto`；删除按钮绝对定位或在 flex 尾端保持占位宽度但 `opacity:0` -> hover/focus-within `opacity:1`（固定 `width: 22px` 防止显隐时文字跳动！比 `margin-left:auto` 抖动更稳）。注意现有 `.tree-row__badge { margin-left: auto }` 与删除按钮 `margin-left:auto` 导致多 auto margin；统一去掉 badge 后由 `.tree-row__name { flex:1 }` 把右侧元素推到最右。
  - 移除 `<span class="tree-row__badge">`；文件行 `:title="fileRowTitle"`（`binary` 时 `${node.path}（${t('cd.binaryBadge')}）` 或英文走 i18n `cd.binaryFileTooltip`），`:aria-label` 同步含名称与二进制说明。保留 `cd.binaryBadge` 键供 tooltip 复用。
- 左列宽度：`WorkspaceEditorBody.vue` 两处非折叠网格模板中 `minmax(13rem, 16rem)` 改为 `minmax(15rem, 20rem)`（`.editor-body-grid` 与 `.editor-body-grid.is-dock-open`），窄屏媒体查询不变。

### 11. 代码审查与交互红线落实

- 新增/修改方法 ≤20 行、类与文件 ≤350 行（新文件严格满足；`FileTreeNode.vue`、`WorkspaceFileTree.vue`、`AppHeader.vue`、`PlatformLayout.vue` 等修改文件注意新增逻辑放新模块而非继续膨胀超长文件；`AppHeader.vue` 已约 597 行，**不**把偏好 UI 大段塞进 `AppHeader.vue`，而是新建小组件 `SessionCachePreferenceControl.vue` 在 `AppHeader` 用户菜单模板里只加 1 行 `<SessionCachePreferenceControl />` 并导入，满足最小触碰与文件拆分）。
- 所有新增函数写多行中文 JSDoc（`/**`、`*/` 独占行，`@param`、`@returns`、`@author lvdaxianer@yeah.net`、`@date 2026-12-26`），箭头函数也同样写；新增 Vue 组件在顶部 script 或模块块写组件说明注释。条件分支配中文注释说明触发条件，if 设置值时写对应 else 默认值；布尔变量以 `is`/`has`/`can`/`should` 开头；魔法数字与状态字符串集中到 `constants.ts` / 枚举；捕获特定错误类型（`error instanceof ...`），不静默吞错；无未使用 import/变量。注释比例在新 TS/ Java 文件通过完整 JSDoc 与方法注释尽量达到 40% 以上。
- 前端列表/轮询防闪屏：小卡片列表 `v-for :key="item.key"`，加载条件只看 `items.length` 不看 `refreshing`，行内 `ElBadge`/圆点 + 文字，可点击行是原生 `<button type="button">` 最小高度 ≥40px，键盘 Tab 顺序 = 视觉顺序，`aria-current` 或状态文本表明当前抽屉打开项，不仅依赖颜色。
- 抽屉非模态不遮挡小卡片；路由离开登录页或登出时 `monitorStore.stop()` 清理 SSE、计时器和缓存，防止后台继续轮询。

## Risks / Trade-offs

- [Runtime `/state` 候选最多 32 个，极端情况下第 33 个之后的运行会话不在候选内] → 候选 SQL 按 `updatedAt` 倒序取最近活跃 16+16 个；运行会话事件推进会更新 `lastEventSequence`/`updatedAt` 或前端每次运行心跳，项目 10 个上限场景下 32 候选窗口充足；在 API 文档中如实说明候选窗口。
- [热缓存 2 个 `<nexum-chat>` 常驻会各占 1 条 SSE 持续流] → 总持续 SSE 预算硬编码 4，hub 实时计算可用后台流额度并随时 abort 超额低优订阅；普通 API 至少保留 2 条 HTTP/1.1 连接；后台其余会话由 5s 有界批量快照覆盖，状态仍然准确。
- [原生 `<KeepAlive>` 温缓存恢复会重新挂载内部 `<nexum-chat>`，未发草稿由快照恢复而非原地保留] → 产品已确认热缓存内草稿/滚动原样保留、温缓存走快速快照恢复；不为温缓存写脆弱的 textarea DOM 抓取 hack。
- [合并目录的显示名不是真实目录名] → 视图层单独使用 `displayName`，`id`/`path`/删除/新建/右键/提示全部使用真实 `path`；单测覆盖合并目录删除与新建路径。
- [工作区源准备逻辑与工作台页同时触发首次仓库准备] → 当处于该工作区工作台页时单实例规则直接聚焦原页面而不开抽屉；从其他页面打开时只在检测到本地存储存在尚未发送的源准备记录时按 `source-preparation.ts` 的串行锁/存储标记处理（复用其已有 `sourcePreparationSending` 防重机制），不重复发送。实施时核对 `source-preparation.ts` 的幂等键，若其内部无跨组件锁则在抽屉加载器内加 `Map<string, Promise>` 单飞去重。
- [权限 `menu:sessions` OR `menu:projects` 放开接口入口] → 服务层仍严格按 `actor.platformId()`、`ownerId`/`isPlatformAdmin()` 过滤两来源数据，拥有项目菜单的用户拿不到任何不属于自己的私有快速会话；补充专门的越权回归测试。

## Migration Plan

- 纯增量功能，无数据库迁移、无环境变量新增、无依赖新增；后端先部署也能独立工作（前端未接入时接口空闲）。
- 回滚方式：前端隐藏 `SessionFocusDock` 即完全恢复原界面（`AppHeader` 一个偏好控件一行移除即无入口）；后端删除新 Controller/Service/Repository 方法不影响既有表和会话桥接；文件树回滚为组件恢复即还原。
- 上线验证顺序：后端 `/session-monitors` 单测与鉴权测试 → 文件树组件测试与双视口截图 → 会话小卡片/抽屉/缓存单测与 E2E → 全量前端单测、typecheck/build、后端相关测试、`openspec validate --strict`。

## Open Questions

无。
