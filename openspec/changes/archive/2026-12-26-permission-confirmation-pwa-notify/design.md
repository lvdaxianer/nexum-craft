# Design

## Context

`nexum-ai@1.3.0` 的实际源码确认：

- SSE 事件 `permission.requested` 的 `data` 字段为 `{ requestID, action, resource, space?, reason? }`，顶层事件带 `sessionID` 与 `sequence`；另有兼容 `agent.permission.resolved` 映射出的 `permission.resolved`（普通 Broker 主要不主动推，因此不能仅依赖它清理已处理请求）。
- `client.experimental.nexum.session.permission.list` 实际请求 `GET /api/nexum/session/{id}/permission`（`requestJson` envelope `{ data: [...] }`，元素为 `{ id, sessionID, action, resource, reason? }`）；`permission.reply` POST `/api/nexum/session/{id}/permission/{requestID}/reply`，body 为 `{ decision }`（原生 adapter 的 `replyPermission` 已调用它）。这些路径均匹配 Spring 三个桥接的 `SESSION_PATH` 正则（`^/(?:api/nexum|api/experimental/nexum)/session/([^/]+)(?:/.*)?$`），快速会话桥接会把平台 ID 段重写为 Runtime ID，工作区桥接要求 Runtime `sessionId`（可通过 `getSessionBindingRequest` 解析）。
- `client.js` 的 `requestEvents` 在内部重连循环里自动把 `afterSequence` 更新为已见最大 sequence 拼入重连 URL（`Last-Event-ID` 由 fetch EventSource 兼容逻辑处理），而现有 `progress-hub` 也在外层维护 `sequences` 游标并在 `onGap` 请求快照刷新。
- 平台已有 `utils/system-notify.ts`（管理 `nexum.systemNotifyEnabled` 开关、Notification 权限申请与 `sendSystemNotification`）和顶栏 `SystemNotifyToggle` 铃铛开关；当前 `sendSystemNotification` 只用 `new window.Notification` 且同步返回。`vite-plugin-pwa` 使用默认 `generateSW` 策略，未注入自定义 `notificationclick` 代码。

## Goals / Non-Goals

**Goals:**

- 在窗口隐藏时，通过 SSE `permission.requested` 实时发现授权请求，并通过周期性 `GET .../permission` 补偿漏掉的事件与已处理的请求。
- 多会话、多请求同时到达时合并为 **1 条**通知；用防抖窗口 + 最小发送间隔控制频率，同一请求不重复通知。
- 通知复用既有系统通知开关（`nexum.systemNotifyEnabled` 且 `permission === 'granted'`）和图标，固定 `tag` 使系统层面也只保留一张最新卡片。
- 点击通知聚焦窗口并直接打开对应会话的原生聊天抽屉（原生权限卡片完成批准/拒绝）。

**Non-Goals:**

- 不在通知到达或点击时自动调用 `allow_once` 替用户审批（安全要求：必须由用户在原生审批 UI 明确点击批准）。
- 不修改 `vite.config.ts` 的 PWA `generateSW` 策略，不新增自定义 Service Worker 文件。
- 不修改 Spring 桥接白名单、权限策略接口或数据库结构，不新增环境变量。

## Decisions

### Decision: 页面 Notification 优先、Service Worker showNotification 兜底

新增 `sendPwaSystemNotification(options): Promise<boolean>` 到 `utils/system-notify.ts`：

1. 校验 `Notification.permission === 'granted'` 且 `isSystemNotificationEnabled()`，否则返回 false。
2. 优先尝试 `new window.Notification(title, { body, tag, icon })`：桌面 Chrome/Edge/Firefox 均支持且 `notification.onclick` 在页面上下文直接执行 `window.focus()`、`options.onClick?.()`、`notification.close()`，无需 Service Worker 事件转发即可实现点击直达抽屉。
3. 若构造器抛异常（部分移动端/已安装 PWA 运行时禁止页面构造器），回退到 `navigator.serviceWorker.ready`（带 1 秒超时保护）调用 `registration.showNotification`，同样传固定 `tag` 与 `icon`。

不改动既有同步 `sendSystemNotification` 的行为，任务完成通知等其他调用方零回归。

### Decision: 纯函数参数化的防抖与最小间隔调度器

`permission-notify-scheduler.ts` 导出 `computePermissionNotifyDelayMs(timing, config)` 纯函数与 `createPermissionNotificationScheduler(deps)` 工厂。配置默认值放 `constants.ts`：

- `PERMISSION_ALERT_DEBOUNCE_MS = 4000`（最后一次新请求后静默 4 秒触发合并）
- `PERMISSION_ALERT_MIN_INTERVAL_MS = 8000`（相邻两次通知至少间隔 8 秒，实现“几秒内只发一次”）
- `PERMISSION_ALERT_MAX_BATCH_WAIT_MS = 15000`（单批自首条未通知请求起最长等 15 秒，防止持续高频事件无限推迟）

到期延迟公式（均基于注入时钟 `now()`）：

```text
quietDue  = latestReportAt + debounceMs
capDue    = batchStartedAt + maxBatchWaitMs
rateDue   = lastSentAt + minIntervalMs（首次为 0）
dueAt     = max(min(quietDue, capDue), rateDue)
delayMs   = max(0, dueAt - now)
```

去重与对账规则：

- 以 `${targetKey}::${requestID}` 为去重键；`notifiedKeys`（有界 LRU Set，上限 300）记录已进入过通知批次的键，补偿查询再次返回同一 pending 请求时不会重复弹窗。
- `report(item)` 仅接受 `parseFocusTarget(item.targetKey)` 合法且非空 `requestID` 的输入；同批次内重复 `report` 只更新展示字段不重置 `batchStartedAt`（防抖 `latestReportAt` 仍可刷新，但受 `capDue` 限制）。
- `reconcileTarget(targetKey, pendingItems)` 用于补偿查询返回后：先移除本批中属于该 `targetKey` 但已不在 `pendingItems` 里的待通知项（已在别处被处理），再对新出现的未通知项调用 `report`；批次为空则取消定时器，非空则按公式重算到期时间。该方法内部拆分小函数保持每个函数 ≤20 代码行。
- `removeRequest(targetKey, requestID)`（响应可选的 `permission.resolved`）与 `clearTarget(targetKey)`（响应会话 `run.settled` / `session.completed` 等终态事件）及时从批次移除对应项。
- `dismissBatch()`（窗口恢复可见时调用）取消定时器、清空当前批次并把其中键加入 `notifiedKeys`，避免用户已回到页面后又被刚看过的请求轰炸。定时器触发时再次检查 `isWindowHidden()`，为 false 则走 `dismissBatch()` 不调用 `onFlush`。
- 批次最多聚合 `PERMISSION_ALERT_MAX_BATCH_ITEMS = 50` 条防内存膨胀；调度器完全通过注入的 `setTimer`/`clearTimer`/`now`/`isWindowHidden` 驱动，便于假时钟精确单测。

### Decision: SSE 旁路复用 progress-hub ingest，隐藏态补偿走有界 GET /permission

- `ProgressHubOptions` 增加可选 `onSessionEvent?: (key: string, event: NexumEvent) => void`，在 `ingest(key, event)` 中调用（覆盖后台 SSE 流与抽屉 `wrapAdapterWithTap` 流，二者都汇入 `ingest`）。不改变现有 SSE 预算、热槽互斥或 `afterSequence` 游标逻辑（重连游标已由 `requestEvents` 与 `sequences` 保证）。
- `progress-hub-runtime.ts` 支持 `setProgressHubSessionEventListener(listener)`：创建共享 hub 时 `onSessionEvent` 转发给当前注册的监听器，并在重置 hub 时清空监听器。监听器的注册由权限通知控制器负责，避免模块间直接循环引用。
- 新增 `permission-notification-gateway.ts`：
  - `listSessionPendingPermissions(target, sessionId, options)`：根据 `MonitorTarget` 计算 Spring 桥接基础地址（WORKSPACE → `/api/v1/workspaces/{id}/session/nexum`，QUICK → `/api/v1/sessions/{id}/nexum`，均走 `resolveNexumBaseUrl`），用 `createAuthenticatedFetch` 请求 `${baseUrl}/api/nexum/session/{sessionId}/permission`（`sessionId` 对快速会话传平台 ID 即可由桥接重写），带默认 2500ms 超时合并外部 `AbortSignal`，校验 envelope `data` 数组并规范化为 `{ requestID: String(item.id ?? item.requestID), action, resource, reason }`（双兼容 `id`/`requestID`）。非 2xx 或结构非法返回空列表并抛/返回结果状态供调用方区分（选择抛异常由补偿循环按单目标容错跳过，避免把「接口报错」误判为「已全部批准」而清掉真实 pending 批次！）。
  - 注意设计要点：**补偿查询失败时绝不能调用 reconcile 清空该会话批次**，只有成功拿到 `200` 列表时才对账，防止短暂网络抖动造成漏通知。
- 新增 `permission-notification-controller.ts`：
  - 纯控制器 `createPermissionNotificationController(options)`（所有外部副作用通过 options 注入：`fetchPending(target)`、`resolveItems()`、`openTarget(targetKey)`、`isWindowHidden()`、`notifyContent` 等）便于无浏览器单测。
  - `handleSessionEvent(targetKey, event)` 处理 `permission.requested`（解析 `data.requestID` 与字段，附加 `sessionTitle` 和 `targetKey` 入调度器）、`permission.resolved` 与终态事件清理。
  - 隐藏态补偿定时器周期 `PERMISSION_COMPENSATION_INTERVAL_MS = 8000`：仅当 `isWindowHidden()` 且系统通知开启并有权限时执行；候选目标取 `store.items` 与 `store.recentItems` 合并去重后状态为 `RUNNING` 或 `WAITING_APPROVAL` 的前 `PERMISSION_COMPENSATION_MAX_SESSIONS = 10` 个目标。用固定并发度 2 的简易 worker 池顺序拉取（拉取前解析连接：快速会话直接用 `conversationSessionId`，工作区通过缓存 60 秒的绑定查询解析 Runtime `sessionId`），成功后 `scheduler.reconcileTarget`，失败仅跳过该目标。用 `inFlight` 标志保证上一轮未完成时跳过下一轮。窗口从隐藏变为可见时触发 `scheduler.dismissBatch()`。

### Decision: 点击通知打开目标会话抽屉原生审批

控制器收到 `onFlush(items)` 时格式化标题与正文（i18n 文案）：

- 单条：标题 `权限确认：{会话标题}`，正文 `请求执行 {action}：{resource}`（资源截断至 120 字符）。
- 多条：标题 `{count} 项操作待授权确认`，正文 `涉及会话：{前 3 个去重会话标题或更多说明}。点击前往确认`。

`tag` 固定为 `'nexum-permission-confirmation'`（固定 tag 在系统通知中心也只替换同一位置的一张卡片）。`onClick` 回调由 `SessionFocusDock` 注入：若目标已在当前完整页展示则聚焦原聊天，否则 `router.push` 合并 query 并设置 `focusSession = item.targetKey`（复用 Dock 既有抽屉打开与 `openCacheTarget` 逻辑），浏览器窗口由通知 `onclick` 先 `window.focus()` 聚焦。

挂载放在 `SessionFocusDock.vue`：登录且 `enableMonitor` 时 `onMounted` 启动控制器（注册 hub 事件监听器、订阅 `visibilitychange` 启动补偿定时器并立即执行一次隐藏补偿）；组件卸载或登出时 `stop()` 清理定时器与监听器。E2E 中通过覆盖 `document.visibilityState` 为 `hidden` 并触发 `visibilitychange` 驱动真实浏览器行为验证。

## Risks / Trade-offs

- [Risk] 移动端 PWA 回退到 `registration.showNotification` 后点击事件在 Service Worker 内，无自定义 SW 时点击跳转无法由页面 `onclick` 完成。→ Mitigation: 桌面主环境（macOS/Windows/Linux 浏览器）均走页面 Notification 完整支持点击直达抽屉；SW 兜底保证通知本身能发出并带固定 tag。本次明确不引入 `injectManifest` 重构 PWA 构建策略。
- [Risk] 用户未开启系统通知（铃铛未点亮或浏览器权限非 granted）时收不到 PWA 通知。→ Mitigation: 尊重既有开关，不强制弹权限申请；在文档与交付说明中提示点击顶栏铃铛开启，小卡片本身也显示待审批状态兜底。
- [Risk] 隐藏时超过 SSE 预算（4 条）的非运行中会话漏掉实时 `permission.requested`。→ Mitigation: 8 秒隐藏态 `GET /permission` 补偿覆盖最多 10 个活跃/待审批会话，补偿超时仅 2.5 秒且并发 ≤2，不对主轮询产生阻塞。
- [Risk] 多目标同一请求重复经 SSE 与补偿进入调度器。→ Mitigation: 按 `targetKey::requestID` 双层去重（批次 Map + 已通知 LRU Set），确保只发一次。

## Migration Plan

纯前端变更，无数据库或服务端迁移。部署后用户刷新页面（PWA Service Worker 按既有 `registerType: 'prompt'` 提示更新或刷新加载新 bundle）即可生效。回滚为回退前端提交。

## Open Questions

None.
