# Design

## Context

后端 `SessionMonitorCandidateLoader` 目前按 `updatedAt` / `lastMessageAt` 取两来源最近活跃候选，而 `SessionBindingRepository.recordEventSequence` 会在每次事件检查点时刷新 `b.updated_at`。因此 `updatedAt` 反映的是 Runtime 后台活跃度，不是用户打开行为。若把「最近打开」定义为 `updatedAt` 排序，用户刚点开查看的旧会话仍可能被刷掉。

另一方面，前端 `SessionFocusDock` 常驻于已认证 `PlatformLayout`，已经掌握抽屉打开（`focusSession` 参数、行点击）和完整页展示（工作区会话路由、`/sessions?session=`）的全部入口；监控接口也已有单次请求内并发聚合 Runtime `/state`、短 TTL 缓存、单飞合并与最近快照降级的完整能力。

## Goals / Non-Goals

**Goals:**

- 用真实用户打开行为作为「最近打开」排序依据，跨刷新保留并按平台用户隔离。
- 监控接口一次请求同时返回分页主列表 `items` 与请求指定的 `recentItems`，不增加前端轮询请求次数。
- 保证归属 fail-closed、参数有界（`recentKeys` ≤ 10）、缓存键隔离、同一 Runtime 会话单批只聚合一次。
- 小卡片分组上限严格为进行中 ≤5、最近打开 ≤5、总展示行数 ≤10、组间不重复，列表内部滚动且滚动条可用。

**Non-Goals:**

- 不新增数据库表或 `last_opened_at` 字段，不跨设备同步最近打开记录。
- 不改动小卡片定位联动、抽屉缓存上限、热槽 KeepAlive 与 SSE 预算规则。
- 不把「最近打开」做成自定义筛选 Tab；两个分组始终同时展示。

## Decisions

### Decision: 前端按用户记录最近打开键，随现有轮询一次性传给后端

新建 `recent-opened.ts`：`createRecentOpenedTracker(storage, ownerId)` 使用存储键 `nexum.sessionFocus.recentOpened.<ownerId>`，保存按打开时间倒序的 `{ key, openedAt }[]`（去重时把最新记录移到最前，最多持久化 20 条以便淘汰稳定；读取时校验每项 `key` 能被 `parseFocusTarget` 解析）。组件在读取时通过 `useRecentOpenedTracker(() => authStore.currentUser?.id)` 获取当前用户对应的响应式实例。

`SessionFocusDock` 在三类时机调用 `recordOpen(targetKey)`：
1. 点击小卡片行打开抽屉或聚焦原页会话时；
2. 路由 `focusSession` 参数成功打开抽屉时（覆盖刷新恢复、浏览器前进后退、直接粘贴 URL）；
3. 完整会话页路由变化时：`path` 匹配 `/workspaces/{id}/session` 提取 `id`，或路由名为 `sessions` 且 `route.query.session` 为合法 ID 时。

每次监控轮询把最近键前 `MONITOR_RECENT_MAX_ITEMS`（5）个作为 `recentKeys`（逗号连接，键中不含逗号）传给 `listSessionMonitors`；无最近键时保持原有请求 query 与三参数 `fetchMonitors` 调用形态以兼容现有调用方。当用户在抽屉/页面打开新会话导致最近键列表变化时，立即触发一次 `store.refreshNow()` 使最近分组即时刷新而无需等下一轮 5 秒轮询。

### Decision: 后端在现有接口上增量扩展 `recentKeys` 与 `recentItems`

- `SessionMonitorController.list` 增加 `@RequestParam(value = "recentKeys", required = false) List<String> recentKeys` 与 `@Size(max = 10)` 约束；为空时仍调用三参数 `service.list(actor, page, size)`（兼容既有 Mockito 契约测试），非空时调用四参数重载。
- `SessionMonitorPageResponse` 增加第 5 个分量 `List<SessionMonitorItemResponse> recentItems`，紧凑构造器做 `List.copyOf` 与 null 兜底，同时保留四参数构造器重载委托为 `List.of()`，保证旧代码与旧响应反序列化兼容。
- `SessionMonitorQuerySpec` 增加第 6 个分量 `List<String> recentKeys`，提供五参数兼容构造器，规范化为不可变副本；因此 `SessionMonitorCache` 的页缓存与 `singleFlight` 自动按不同 `recentKeys` 集合隔离，不会串组。
- `SessionMonitorRecentKeyCodec`（包内小工具类）负责解析与规范化：识别 `workspace:`、`quick:` 前缀及 UUID 段；非法前缀、非法 UUID 与空白项直接忽略（不会触发越权查询）；`normalize(raw)` 按原顺序去重并截取前 `RECENT_KEYS_MAX`（10）个合法 key，提供 `workspaceIds(keys)`、`quickIds(keys)` 与 `toKeys` 辅助。
- `SessionMonitorService` 在 `recentKeys` 非空时校验原始传入 key 数不超过 10（超出抛 `ProjectException(ApiErrorCode.VALIDATION_ERROR)`），通过 `loader.loadRecent(filter, workspaceIds, quickIds)` 走只读短事务 SQL `IN` 查询（仓储方法复用与 `findMonitorCandidates` 完全相同的 `platformId`、`ACTIVE`、`archived=false`、`ownerId` 条件，外加 `b.workspaceId in :workspaceIds` 或 `s.id in :sessionIds`）。`loadRecent` 在对应 ID 列表为空时不调用仓储，避免空 `IN` 语法差异。
- 聚合前用 `LinkedHashMap` 按 `candidate.key()` 合并基础候选与最近候选（基础在前），保证同一 Runtime 会话只拉取一次状态；聚合结果列表用于既有 `slicePage` 生成 `items`，同时构建 `key -> item` Map，按规范化后的 `recentKeys` 顺序输出 `recentItems`。前端再按 key 去重排除已进入「进行中」组的项。

### Decision: 前端双分组纯函数与列表内部滚动

- 新增 `mini-card-groups.ts` 纯函数 `selectMiniCardGroups(items, recentItems, recentKeys)`：
  - `active`：从 `items` 过滤 `MONITOR_ACTIVE_STATUSES`（`WAITING_APPROVAL`、`WAITING_QUESTION`、`RUNNING`），保持传入顺序（后端已按优先级+活跃时间排序），取前 `MONITOR_GROUP_ACTIVE_LIMIT = 5` 条；
  - `recent`：按 `recentKeys` 顺序从 `recentItems` 映射（若某项也在 `items` 中可回退），剔除 key 已出现在 `active` 中的项，取前 `MONITOR_GROUP_RECENT_LIMIT = 5` 条。
- Store 增加 `recentItems` shallowRef 与 `findMonitorItem(key)` 方法（同时查 `items` 与 `recentItems`）；`mergeMonitorItems` 泛化为带可选上限参数供两处复用，未变化行复用原引用避免闪烁。
- `SessionFocusMiniCard.vue` 渲染两个非交互分组标题（`进行中` / `最近打开` + 组内数量，含 `data-testid` 便于测试）与 `.mini-session` 行按钮（保留原有类名与 `data-session-key`）；`.session-mini-card__list` 设置 `max-height: 20rem; overflow-y: auto; scrollbar-width: thin;` 并加 WebKit 滚动条宽度样式，使约 5 至 6 行可见、两组满 10 行时出现明显内部滚动。组标题计数为当前组实际行数，标题栏徽章计数为两行数之和。`SessionFocusDock.handleSelectRow` 与抽屉头部状态通过 `store.findMonitorItem(key)` 查找，使不在 `store.items` 前 10 内的最近会话也能正常打开抽屉并显示标题与状态。

## Risks / Trade-offs

- [Risk] 最近打开记录仅存本机 localStorage，换浏览器或清缓存后需要重新积累。→ Mitigation: 需求本身按用户本机浏览习惯定义；存储键按用户 ID 隔离，最多存 20 条避免膨胀。
- [Risk] 用户传入 5 个最近键且与基础候选完全不重叠时，单批最多聚合 32+10 个候选，增加少量并发任务。→ Mitigation: 网关信号量仍限制在途并发为 8，整批超时仍为 1800ms，最近候选只按 `IN` 精确查 ≤10 行。
- [Risk] 新打开的会话刚写入 localStorage 但接口 5 秒缓存导致 `recentItems` 延迟出现。→ Mitigation: `recentKeys` 加入缓存键，不同最近键集合不共享页缓存；前端在最近键变化时主动 `refreshNow`。
- [Risk] 旧前端与后端短暂混部时旧前端忽略 `recentItems`，旧后端忽略未知 query 参数 `recentKeys` 时前端 `recentItems` 兜底为空数组。→ Mitigation: 前端对 `recentItems` 非数组时回退 `[]`，类型声明为可选字段，双向兼容不报错。

## Migration Plan

无需数据库迁移。先部署后端（接口向后兼容），再部署前端（或同步发布）；旧用户无最近记录时「最近打开」组在首次打开会话后出现。回滚为回退对应前后端提交即可。

## Open Questions

None.
