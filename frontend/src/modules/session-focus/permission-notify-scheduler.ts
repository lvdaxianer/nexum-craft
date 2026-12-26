import { translate } from '@/i18n'
import {
  PERMISSION_ALERT_DEBOUNCE_MS,
  PERMISSION_ALERT_MAX_BATCH_ITEMS,
  PERMISSION_ALERT_MAX_BATCH_WAIT_MS,
  PERMISSION_ALERT_MIN_INTERVAL_MS,
  PERMISSION_ALERT_NOTIFIED_HISTORY_MAX,
} from './constants'
import { parseFocusTarget } from './types'

export interface PermissionAlertInput {
  readonly targetKey: string
  readonly requestID: string
  readonly sessionTitle: string
  readonly action: string
  readonly resource: string
  readonly reason?: string
}

export type PermissionAlertItem = PermissionAlertInput & { readonly firstSeenAt: number }

export interface PermissionNotifyTiming {
  readonly now: number
  readonly batchStartedAt: number
  readonly latestReportAt: number
  readonly lastSentAt: number | null
}

export interface PermissionNotifyTimingConfig {
  readonly debounceMs: number
  readonly minIntervalMs: number
  readonly maxBatchWaitMs: number
}

export interface PermissionSchedulerDeps {
  readonly now: () => number
  readonly setTimer: (cb: () => void, delayMs: number) => unknown
  readonly clearTimer: (handle: unknown) => void
  readonly isWindowHidden: () => boolean
  readonly onFlush: (items: readonly PermissionAlertItem[]) => void
  readonly debounceMs?: number
  readonly minIntervalMs?: number
  readonly maxBatchWaitMs?: number
}

export interface PermissionNotificationScheduler {
  readonly report: (input: PermissionAlertInput) => void
  readonly reconcileTarget: (targetKey: string, pending: readonly PermissionAlertInput[]) => void
  readonly removeRequest: (targetKey: string, requestID: string) => void
  readonly clearTarget: (targetKey: string) => void
  readonly dismissBatch: () => void
  readonly dispose: () => void
  readonly batchSize: () => number
}

/**
 * 计算下一次授权通知的到期延迟毫秒数。
 *
 * 同时满足：尾部防抖 quietDue、单批防饥饿上限 capDue 与距上次通知的最小间隔 rateDue；
 * 当最小间隔超过防饥饿上限时以最小间隔为准，保证不会突破通知频率红线。
 *
 * @param timing 当前时间与批次时间点
 * @param config 防抖与间隔阈值配置
 * @returns 距离 now 需要等待的毫秒数（不小于 0）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function computePermissionNotifyDelayMs(
  timing: PermissionNotifyTiming,
  config: PermissionNotifyTimingConfig,
): number {
  const quietDue = timing.latestReportAt + config.debounceMs
  const capDue = timing.batchStartedAt + config.maxBatchWaitMs
  const rateDue = timing.lastSentAt !== null ? timing.lastSentAt + config.minIntervalMs : 0
  return Math.max(0, Math.max(Math.min(quietDue, capDue), rateDue) - timing.now)
}

/**
 * 创建授权请求聚合防抖通知调度器。
 *
 * 通过注入时钟与定时器实现纯逻辑可测性；同一 targetKey+requestID 只通知一次，
 * 仅在窗口隐藏时发送，窗口恢复可见或请求已处理时及时抑制过期批次。
 *
 * @param deps 时钟、定时器、窗口隐藏判断与 flush 回调
 * @returns 调度器操作接口
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createPermissionNotificationScheduler(deps: PermissionSchedulerDeps): PermissionNotificationScheduler {
  const config: PermissionNotifyTimingConfig = {
    debounceMs: deps.debounceMs ?? PERMISSION_ALERT_DEBOUNCE_MS,
    minIntervalMs: deps.minIntervalMs ?? PERMISSION_ALERT_MIN_INTERVAL_MS,
    maxBatchWaitMs: deps.maxBatchWaitMs ?? PERMISSION_ALERT_MAX_BATCH_WAIT_MS,
  }
  // batchByKey 只保存尚未随通知发出的请求项
  const batchByKey = new Map<string, PermissionAlertItem>()
  // notifiedKeys 保存已发出去的通知键，阻止跨批次重复提醒
  const notifiedKeys = new Set<string>()
  let timerHandle: unknown = null
  let batchStartedAt = 0
  let latestReportAt = 0
  // lastSentAt 记录上一次实际发出通知的时刻（首次为 null）
  let lastSentAt: number | null = null
  let disposed = false

  /**
   * 取消当前挂起的防抖定时器并将句柄重置为 null，重复调用保持幂等。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function cancelTimer(): void {
    // 仅在存在待触发定时器句柄时清理并置空
    // timerHandle 为 null 表示当前没有挂起定时器，直接跳过避免误清理外部句柄
    if (timerHandle !== null) {
      deps.clearTimer(timerHandle)
      timerHandle = null
    }
  }

  /**
   * 根据当前批次与最小间隔重算并挂接下一次触发定时器。
   * 批次为空、已销毁或窗口可见时不挂定时器。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function syncTimer(): void {
    cancelTimer()
    // 批次为空、已销毁或窗口当前可见时无需挂定时器（下次可见性变化会清理或触发）
    // 挂接前先清理旧句柄，保证同一时刻最多只有一个到期定时器存在（下次可见性变化会清理或触发）
    if (batchByKey.size === 0 || disposed || !deps.isWindowHidden()) return
    // 每次重算都基于最新 now 与 lastSentAt，确保最小间隔严格不受重复上报影响
    const delayMs = computePermissionNotifyDelayMs(
      { now: deps.now(), batchStartedAt, latestReportAt, lastSentAt }, config,
    )
    timerHandle = deps.setTimer(fireBatch, delayMs)
  }

  /**
   * 将键集合写入有界已通知 LRU 历史并淘汰最旧项。
   * 避免补偿查询反复上报同一 pending 请求造成重复弹窗。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function markKeysNotified(keys: Iterable<string>): void {
    // 先删除再插入让键移动到 Set 末尾，维持近似 LRU 的插入顺序
    for (const key of keys) {
      notifiedKeys.delete(key)
      notifiedKeys.add(key)
    }
    // 超出历史上限时淘汰最久未插入的键，限制内存有界
    while (notifiedKeys.size > PERMISSION_ALERT_NOTIFIED_HISTORY_MAX) {
      const oldest = notifiedKeys.values().next().value
      if (oldest === undefined) break
      notifiedKeys.delete(oldest)
    }
  }

  /**
   * 按去重键从当前待通知批次移除单项。
   * 只删除 Map 项，由调用方决定是否重算定时器。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function removeBatchEntry(key: string): void {
    batchByKey.delete(key)
  }

  /**
   * 上报一条新的待授权请求并纳入防抖批次。
   * 仅窗口隐藏时接收；同键重复上报刷新尾部防抖时间但不重置批次起始时间。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function report(input: PermissionAlertInput): void {
    // 参数非法、已销毁、已通知过或当前窗口未隐藏时不进入待通知批次
    // 窗口可见时用户已能直接看到页面内权限卡，不收集系统通知
    if (disposed || !deps.isWindowHidden()) return
    // targetKey 必须能被现有 focusSession 路由解析，requestID 不能为空
    if (!parseFocusTarget(input.targetKey) || !input.requestID?.trim()) return
    const key = dedupeKey(input.targetKey, input.requestID)
    // 同一请求已弹过通知则忽略后续补偿重复上报
    if (notifiedKeys.has(key)) return
    // 批次容量达到上限时不再追加新键，防止极端洪峰撑大内存
    if (!batchByKey.has(key) && batchByKey.size >= PERMISSION_ALERT_MAX_BATCH_ITEMS) return
    // 批次由空变非空时记录批次起始时间，作为防饥饿计算起点
    if (batchByKey.size === 0) batchStartedAt = deps.now()
    latestReportAt = deps.now()
    batchByKey.set(key, { ...input, firstSeenAt: batchByKey.get(key)?.firstSeenAt ?? latestReportAt })
    syncTimer()
  }

  /**
   * 用某会话的权威 pending 列表对账批次。
   * 移除该目标已不在 pending 的旧项，并补充上报新出现的未通知项。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function reconcileTarget(targetKey: string, pending: readonly PermissionAlertInput[]): void {
    // 先提取服务端仍 pending 的 requestID 集合用于保留判断
    const keepIds = new Set(pending.map((item) => item.requestID))
    for (const [key, item] of batchByKey) {
      // 仅清理同目标下已不在服务端 pending 列表中的请求，其它会话互不影响
      if (item.targetKey === targetKey && !keepIds.has(item.requestID)) removeBatchEntry(key)
    }
    // 再逐项上报新出现的请求（report 内部自动跳过已通知过的键）
    for (const item of pending) report(item)
    // 对账可能清空批次或留下空定时器，最后统一对齐一次定时器状态
    syncTimer()
  }

  /**
   * 按请求 ID 移除单条已解决授权（如收到 permission.resolved 事件时调用）。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function removeRequest(targetKey: string, requestID: string): void {
    removeBatchEntry(dedupeKey(targetKey, requestID))
    syncTimer()
  }

  /**
   * 清理某目标会话当前批次的全部待通知项（在会话运行终态事件时调用）。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function clearTarget(targetKey: string): void {
    for (const [key, item] of batchByKey) {
      if (item.targetKey === targetKey) removeBatchEntry(key)
    }
    syncTimer()
  }

  /**
   * 抑制并清空当前批次，把其中键标记为已通知。
   * 用于窗口恢复可见或定时器触发瞬间发现窗口已可见的场景。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function dismissBatch(): void {
    // 抑制前先把键记入已通知集合，防止窗口马上再隐藏时旧请求重新弹窗
    markKeysNotified(batchByKey.keys())
    batchByKey.clear()
    cancelTimer()
  }

  /**
   * 定时器到期回调：再次检查窗口隐藏状态后一次性聚合发出全部批次项。
   * 发出后记录 lastSentAt 供下一批最小间隔计算使用。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function fireBatch(): void {
    timerHandle = null
    if (disposed) return
    // 触发瞬间若窗口已恢复可见，按已展示策略抑制整批通知
    if (!deps.isWindowHidden()) {
      dismissBatch()
      return
    }
    // 拷贝当前批次快照后立即清空批次 Map 并登记已通知键
    const items = Array.from(batchByKey.values())
    markKeysNotified(batchByKey.keys())
    batchByKey.clear()
    // 只有非空批次才真正回调发送并记录本次发送时间
    lastSentAt = deps.now()
    if (items.length > 0) deps.onFlush(items)
  }

  /**
   * 销毁调度器并释放定时器与全部内部集合，之后忽略一切上报。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function dispose(): void {
    disposed = true
    batchByKey.clear()
    notifiedKeys.clear()
    cancelTimer()
  }

  return {
    report, reconcileTarget, removeRequest, clearTarget, dismissBatch, dispose,
    batchSize: () => batchByKey.size,
  }
}

/**
 * 生成授权确认系统通知的本地化标题与正文（多条聚合时只出一张卡片）。
 *
 * @param items 待通知的授权条目（非空）
 * @returns 标题与正文文案
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function formatPermissionNotification(items: readonly PermissionAlertItem[]): { title: string; body: string } {
  const first = items[0]
  if (items.length === 1 && first) {
    return {
      title: translate('notify.permissionSingleTitle', { title: first.sessionTitle || first.targetKey }),
      body: translate('notify.permissionSingleBody', {
        action: first.action || 'tool', resource: abbreviateResource(first.resource, 120),
      }),
    }
  }
  const uniqueTitles = Array.from(new Set(items.map((item) => item.sessionTitle || item.targetKey)))
  // 正文最多展示前 3 个会话标题，超出用省略号提示还有更多
  const suffix = uniqueTitles.length > 3 ? '…' : ''
  return {
    title: translate('notify.permissionBatchTitle', { count: items.length }),
    body: translate('notify.permissionBatchBody', { sessions: `${uniqueTitles.slice(0, 3).join('、')}${suffix}` }),
  }
}

/**
 * 拼接批次去重键（避免不同 target 下相同 requestID 混淆）。
 *
 * @param targetKey 会话目标键
 * @param requestID 权限请求 ID
 * @returns 去重键字符串
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function dedupeKey(targetKey: string, requestID: string): string {
  return `${targetKey}::${requestID}`
}

/**
 * 截断过长资源文本防止通知正文超长。
 *
 * @param value 原始文本
 * @param maxLength 最大字符数
 * @returns 截断后文本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function abbreviateResource(value: string, maxLength: number): string {
  return value.length <= maxLength ? value : `${value.slice(0, maxLength)}…`
}
