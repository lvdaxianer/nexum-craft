import type { ChatProtocolAdapter, ChatEventSubscription, NexumEvent } from 'nexum-ai/chat-surface'
import { createNexumRunRecoveryTracker } from '@/utils/nexum-recovery-events'
import { MAX_LIVE_SSE, MONITOR_STATUS, STREAM_RETRY_COOLDOWN_MS } from './constants'
import {
  buildRecoveryProgressPatch,
  mapProgressEventToPatch,
  SNAPSHOT_TRIGGER_TYPES,
  TERMINAL_EVENT_TYPES,
  type ProgressRowPatch,
} from './progress-patch'
import type { SessionMonitorItem } from './types'

export { mapProgressEventToPatch, type ProgressRowPatch } from './progress-patch'

export interface HubTargetConnection {
  adapter: ChatProtocolAdapter
  sessionId: string
}

export type HubConnectionResolver = (
  item: SessionMonitorItem,
) => Promise<HubTargetConnection | undefined> | HubTargetConnection | undefined

export interface ProgressHubOptions {
  resolveConnection: HubConnectionResolver
  onPatch: (key: string, patch: ProgressRowPatch) => void
  requestSnapshotRefresh?: () => void
  onSessionEvent?: (key: string, event: NexumEvent) => void
  maxLiveSse?: number
}

export interface SessionProgressHub {
  ingest: (key: string, event: NexumEvent) => void
  syncSubscriptions: (items: SessionMonitorItem[]) => void
  activeBackgroundStreamCount: () => number
  dispose: () => void
}

/**
 * 创建有全局持续 SSE 预算约束的进度订阅调度器。
 *
 * @param options 连接解析器、补丁回调与可选快照刷新回调
 * @returns 订阅调度器实例
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createSessionProgressHub(options: ProgressHubOptions): SessionProgressHub {
  const streams = new Map<string, BackgroundStreamTask>()
  const pendingKeys = new Set<string>()
  const sequences = new Map<string, number>()
  const retryNotBefore = new Map<string, number>()
  const recoveryTracker = createNexumRunRecoveryTracker()
  let cooldownTimer: ReturnType<typeof setTimeout> | undefined
  let lastItems: SessionMonitorItem[] = []
  let desiredKeys = new Set<string>()
  let disposed = false
  const maxLiveSse = options.maxLiveSse ?? MAX_LIVE_SSE

  function ingest(key: string, event: NexumEvent): void {
    processEvent(key, event)
  }

  /**
   * 消费单条事件并返回后台流是否应继续订阅。
   *
   * @param key - 监控目标稳定键
   * @param event - Runtime 会话事件
   * @returns 非最终恢复过程或未达终态时为 true
   * @author lvdaxianer@yeah.net
   * @date 2026-12-31
   */
  function processEvent(key: string, event: NexumEvent): boolean {
    if (disposed) return false
    options.onSessionEvent?.(key, event)
    sequences.set(key, Math.max(sequences.get(key) ?? 0, event.sequence))
    const recovering = recoveryTracker.observe(event)
    const patch = recovering ? buildRecoveryProgressPatch() : mapProgressEventToPatch(event)
    if (patch) options.onPatch(key, patch)
    if (SNAPSHOT_TRIGGER_TYPES.has(event.type)) options.requestSnapshotRefresh?.()
    return !(TERMINAL_EVENT_TYPES.has(event.type) && !recovering)
  }

  function syncSubscriptions(items: SessionMonitorItem[]): void {
    // 已销毁实例忽略后续订阅同步调用；后台预算直接取配置上限 maxLiveSse
    if (disposed) return
    lastItems = items
    desiredKeys = computeDesiredKeys(items, Math.max(0, maxLiveSse))
    for (const key of Array.from(retryNotBefore.keys())) {
      // 清理已退出期望订阅集合的冷却记录，避免 Map 无限增长
      if (!desiredKeys.has(key)) retryNotBefore.delete(key)
    }
    for (const key of Array.from(streams.keys())) {
      // 已超出预算或不再是高优目标的后台流立即停止并从计数中移除。
      if (!desiredKeys.has(key)) stopStream(key)
    }
    startMissingStreams(items)
  }

  function activeBackgroundStreamCount(): number {
    return streams.size
  }

  function dispose(): void {
    if (disposed) return
    disposed = true
    if (cooldownTimer !== undefined) clearTimeout(cooldownTimer)
    cooldownTimer = undefined
    retryNotBefore.clear()
    desiredKeys = new Set()
    for (const key of Array.from(streams.keys())) stopStream(key)
  }

  function startMissingStreams(items: SessionMonitorItem[]): void {
    const now = Date.now()
    for (const item of items) {
      if (!desiredKeys.has(item.key) || streams.has(item.key) || pendingKeys.has(item.key)) continue
      // 失败冷却期内的目标不立即重开流，避免断流-刷新-重开紧循环放大后端压力
      if ((retryNotBefore.get(item.key) ?? 0) > now) continue
      void openStream(item)
    }
  }

  /**
   * 调度下一次冷却到期重试：合并为一个定时器，到期清理过期冷却项并重新同步订阅。
   *
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function scheduleCooldownRetry(): void {
    if (cooldownTimer !== undefined) clearTimeout(cooldownTimer)
    const now = Date.now()
    const times = Array.from(retryNotBefore.values()).filter((t) => t > now)
    if (!times.length || disposed) return
    cooldownTimer = setTimeout(() => {
      cooldownTimer = undefined
      if (disposed) return
      const currentTime = Date.now()
      for (const [key, until] of retryNotBefore) {
        // 删除已经到期的冷却记录后再触发订阅同步
        if (until <= currentTime) retryNotBefore.delete(key)
      }
      syncSubscriptions(lastItems)
    }, Math.max(0, Math.min(...times) - now))
  }

  async function openStream(item: SessionMonitorItem): Promise<void> {
    pendingKeys.add(item.key)
    try {
      const connection = await resolveSafely(options.resolveConnection, item)
      if (!connection || disposed || !desiredKeys.has(item.key) || streams.has(item.key)) {
        // 异步解析期间预算已变化或实例已销毁时丢弃过期连接，不泄露流。
        return
      }
      const task: BackgroundStreamTask = { key: item.key, controller: new AbortController(), connection }
      streams.set(task.key, task)
      await consumeStream(task)
    } finally {
      pendingKeys.delete(item.key)
    }
  }

  async function consumeStream(task: BackgroundStreamTask): Promise<void> {
    const input: ChatEventSubscription = {
      sessionID: task.connection.sessionId,
      afterSequence: sequences.get(task.key) ?? 0,
      signal: task.controller.signal,
      onGap: async () => {
        options.requestSnapshotRefresh?.()
        return { sequence: sequences.get(task.key) ?? 0, terminal: false }
      },
    }
    try {
      for await (const event of task.connection.adapter.subscribeEvents(input)) {
        if (task.controller.signal.aborted || disposed) break
        if (!processEvent(task.key, event)) break
      }
    } catch (error) {
      handleStreamFailure(task, error)
    } finally {
      if (streams.get(task.key)?.controller === task.controller) streams.delete(task.key)
    }
  }

  function handleStreamFailure(task: BackgroundStreamTask, error: unknown): void {
    if (disposed || task.controller.signal.aborted || isAbortError(error)) return
    // 非主动中断的流异常进入 15 秒冷却期，期间由有界快照轮询兜底对齐状态，到期再尝试恢复流。
    retryNotBefore.set(task.key, Date.now() + STREAM_RETRY_COOLDOWN_MS)
    scheduleCooldownRetry()
    options.requestSnapshotRefresh?.()
  }

  function stopStream(key: string): void {
    const task = streams.get(key)
    // 流已移除时重复停止保持幂等。
    if (!task) return
    streams.delete(key)
    task.controller.abort()
  }

  return { ingest, syncSubscriptions, activeBackgroundStreamCount, dispose }
}

interface BackgroundStreamTask {
  key: string
  controller: AbortController
  connection: HubTargetConnection
}

/**
 * 从运行中会话中按列表顺序挑选前 budget 个需要后台实时流的目标。
 *
 * @param items 当前监控列表
 * @param budget 可用后台流额度（抽屉移除后不再有热槽聊天占用额度）
 * @returns 期望订阅的稳定键集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function computeDesiredKeys(
  items: SessionMonitorItem[], budget: number,
): Set<string> {
  const keys = items
    .filter((item) => item.status === MONITOR_STATUS.RUNNING)
    .slice(0, budget)
    .map((item) => item.key)
  return new Set(keys)
}

/**
 * 安全调用连接解析器并捕获同步或异步异常返回 undefined。
 *
 * @param resolver 连接解析器
 * @param item 监控项
 * @returns 连接信息或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function resolveSafely(
  resolver: HubConnectionResolver, item: SessionMonitorItem,
): Promise<HubTargetConnection | undefined> {
  try {
    return await resolver(item)
  } catch {
    // 解析失败交由快照轮询补齐状态，不影响其它流建立。
    return undefined
  }
}

/**
 * 判断错误是否由取消订阅引起（DOMException AbortError 或同名错误）。
 *
 * @param error 捕获异常
 * @returns 是否中止异常
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isAbortError(error: unknown): boolean {
  return (typeof error === 'object' && error !== null && 'name' in error && (error as { name?: unknown }).name === 'AbortError')
}
