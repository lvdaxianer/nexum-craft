import { shallowRef, type Ref, type ShallowRef } from 'vue'
import { defineStore } from 'pinia'
import { translate } from '@/i18n'
import { listSessionMonitors } from './api'
import {
  MONITOR_DEFAULT_PAGE,
  MONITOR_MAX_BACKOFF_MS,
  MONITOR_MAX_ITEMS,
  MONITOR_PAGE_SIZE,
  MONITOR_POLL_INTERVAL_MS,
  MONITOR_RECENT_QUERY_LIMIT,
} from './constants'
import {
  closeSessionDrawer,
  createSessionCacheState,
  openSessionInCache,
  pinSessionToHot,
  unpinSessionFromHot,
  type SessionCacheState,
} from './chat-cache-manager'
import type { ProgressRowPatch } from './progress-hub'
import type { SessionMonitorItem, SessionMonitorPage } from './types'

export interface MonitorScheduler {
  setTimeout: (callback: () => void, delayMs: number) => unknown
  clearTimeout: (handle: unknown) => void
}

export interface MonitorVisibilitySource {
  isVisible: () => boolean
  subscribe: (listener: () => void) => () => void
}

export interface MonitorLogicDeps {
  fetchMonitors: (page: number, size: number, signal?: AbortSignal, recentKeys?: readonly string[]) => Promise<SessionMonitorPage>
  getRecentKeys?: () => readonly string[]
  scheduler?: MonitorScheduler
  visibility?: MonitorVisibilitySource
}

export interface SessionMonitorLogic {
  items: ShallowRef<SessionMonitorItem[]>
  recentItems: ShallowRef<SessionMonitorItem[]>
  refreshing: Ref<boolean>
  errorMessage: Ref<string>
  lastSyncedAt: Ref<string | null>
  cacheState: ShallowRef<SessionCacheState>
  start: () => void
  stop: () => void
  reset: () => void
  refreshNow: () => Promise<boolean>
  applyProgressPatch: (key: string, patch: ProgressRowPatch) => void
  findMonitorItem: (targetKey: string) => SessionMonitorItem | undefined
  openCacheTarget: (targetKey: string) => void
  closeCacheDrawer: () => void
  pinCacheTarget: (targetKey: string) => void
  unpinCacheTarget: (targetKey: string) => void
}

const HASH_MULTIPLIER = 2
const MAX_EXPONENT_GUARD = 16

/**
 * 按稳定 key 增量合并后端监控行，未变化行复用旧对象引用并限制最多 10 条。
 *
 * @param current 当前列表
 * @param incoming 新接口返回列表
 * @param maxItems 合并后保留的最大条数（默认 MONITOR_MAX_ITEMS）
 * @returns 合并后的新数组（元素引用在未变化时保持不变）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function mergeMonitorItems(
  current: SessionMonitorItem[], incoming: SessionMonitorItem[], maxItems: number = MONITOR_MAX_ITEMS,
): SessionMonitorItem[] {
  const byKey = new Map(current.map((item) => [item.key, item]))
  return incoming.slice(0, maxItems).map((next) => {
    const previous = byKey.get(next.key)
    return previous && isSameMonitorItem(previous, next) ? previous : next
  })
}

/**
 * 创建与 Pinia 解耦的监控核心逻辑（便于假时钟/可见性精确测试，并供 Pinia Store 包装）。
 *
 * @param deps 数据请求与可选调度器/可见性源注入
 * @returns 监控状态与动作集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createSessionMonitorLogic(deps: MonitorLogicDeps): SessionMonitorLogic {
  const scheduler = deps.scheduler ?? createBrowserScheduler()
  const visibility = deps.visibility ?? createBrowserVisibility()
  const items = shallowRef<SessionMonitorItem[]>([])
  const recentItems = shallowRef<SessionMonitorItem[]>([])
  const refreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const lastSyncedAt = shallowRef<string | null>(null)
  const cacheState = shallowRef<SessionCacheState>(createSessionCacheState())

  const controllers = new Set<AbortController>()
  let timerHandle: unknown = null
  let requestSerial = 0
  let failures = 0
  let pollingEnabled = false
  let unsubscribeVisibility: (() => void) | null = null

  function clearScheduledTimer(): void {
    // 仅在存在待触发句柄时清理定时器并置空引用。
    if (timerHandle !== null && timerHandle !== undefined) {
      scheduler.clearTimeout(timerHandle)
      timerHandle = null
    }
  }

  function scheduleNextPoll(): void {
    clearScheduledTimer()
    // 轮询未启动或页面处于后台不可见时暂停排下一次轮询。
    if (!pollingEnabled || !visibility.isVisible()) return
    const delay = computePollDelay(failures)
    timerHandle = scheduler.setTimeout(() => {
      timerHandle = null
      if (pollingEnabled && visibility.isVisible()) void refreshNow()
    }, delay)
  }

  async function refreshNow(): Promise<boolean> {
    const requestId = ++requestSerial
    const controller = new AbortController()
    controllers.add(controller)
    refreshing.value = true
    try {
      const page = await requestPage(deps, controller.signal)
      return commitSuccess(requestId, page)
    } catch (error) {
      return commitFailure(requestId)
    } finally {
      controllers.delete(controller)
      refreshing.value = controllers.size > 0
      scheduleNextPoll()
    }
  }

  function commitSuccess(requestId: number, page: SessionMonitorPage): boolean {
    // 过期响应序号落后于当前最新请求时直接丢弃，不覆盖新数据。
    if (requestId !== requestSerial) return false
    const rawItems = Array.isArray(page?.items) ? page.items : []
    const rawRecentItems = Array.isArray(page?.recentItems) ? page.recentItems : []
    items.value = mergeMonitorItems(items.value, rawItems)
    recentItems.value = mergeMonitorItems(recentItems.value, rawRecentItems, MONITOR_RECENT_QUERY_LIMIT)
    failures = 0
    errorMessage.value = ''
    lastSyncedAt.value = new Date().toISOString()
    return true
  }

  function commitFailure(requestId: number): boolean {
    // 仅最新一次请求的异常才更新错误状态，过期失败响应直接忽略。
    if (requestId !== requestSerial) return false
    failures = Math.min(failures + 1, MAX_EXPONENT_GUARD)
    errorMessage.value = translate('sessionFocus.refreshFailed')
    return false
  }

  function handleVisibilityChange(): void {
    if (!pollingEnabled) return
    if (!visibility.isVisible()) {
      clearScheduledTimer()
      return
    }
    void refreshNow()
  }

  function start(): void {
    if (pollingEnabled) return
    pollingEnabled = true
    unsubscribeVisibility = visibility.subscribe(handleVisibilityChange)
    void refreshNow()
  }

  function stop(): void {
    pollingEnabled = false
    requestSerial += 1
    clearScheduledTimer()
    if (unsubscribeVisibility) {
      unsubscribeVisibility()
      unsubscribeVisibility = null
    }
    controllers.forEach((controller) => controller.abort())
    controllers.clear()
    failures = 0
    refreshing.value = false
  }

  function reset(): void {
    stop()
    items.value = []
    recentItems.value = []
    cacheState.value = createSessionCacheState()
    errorMessage.value = ''
    lastSyncedAt.value = null
  }

  function applyProgressPatch(key: string, patch: ProgressRowPatch): void {
    const index = items.value.findIndex((row) => row.key === key)
    // 未在监控列表中找到该键时忽略过期事件补丁。
    if (index < 0) return
    const current = items.value[index]
    if (!current || !hasRowPatchChange(current, patch)) return
    const next = items.value.slice()
    next[index] = { ...current, ...pickDefinedPatch(patch) }
    items.value = next
  }

  function openCacheTarget(targetKey: string): void {
    cacheState.value = openSessionInCache(cacheState.value, targetKey)
  }

  function closeCacheDrawer(): void {
    cacheState.value = closeSessionDrawer(cacheState.value)
  }

  function pinCacheTarget(targetKey: string): void {
    cacheState.value = pinSessionToHot(cacheState.value, targetKey)
  }

  function unpinCacheTarget(targetKey: string): void {
    cacheState.value = unpinSessionFromHot(cacheState.value, targetKey)
  }

  /**
   * 在主列表与最近目标列表中按稳定键查找监控项。
   *
   * @param targetKey 监控稳定键
   * @returns 命中的监控项或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function findMonitorItem(targetKey: string): SessionMonitorItem | undefined {
    return items.value.find((row) => row.key === targetKey) ?? recentItems.value.find((row) => row.key === targetKey)
  }

  return {
    items, recentItems, refreshing, errorMessage, lastSyncedAt, cacheState,
    start, stop, reset, refreshNow, applyProgressPatch, findMonitorItem,
    openCacheTarget, closeCacheDrawer, pinCacheTarget, unpinCacheTarget,
  }
}

let defaultRecentKeysProvider: () => readonly string[] = () => []

/**
 * 注册全局监控 Store 默认的最近键提供者（由常驻 Dock 注入按用户隔离的最近打开记录）。
 *
 * @param provider 返回当前最近目标键列表的函数
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function setMonitorRecentKeysProvider(provider: () => readonly string[]): void {
  defaultRecentKeysProvider = provider
}

/**
 * Pinia 会话监控 Store：供 PlatformLayout 级组件跨路由共享。
 */
export const useSessionMonitorStore = defineStore('session-monitor', () => {
  const logic = createSessionMonitorLogic({
    fetchMonitors: (page, size, signal, recentKeys) => listSessionMonitors(page, size, signal, recentKeys),
    getRecentKeys: () => defaultRecentKeysProvider(),
  })
  return { ...logic }
})

/**
 * 执行单页监控请求：有最近键时追加第四参数，无最近键时保持三参数调用兼容既有调用方。
 *
 * @param deps 请求依赖与最近键提供者
 * @param signal 本次请求取消信号
 * @returns 监控分页响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function requestPage(deps: MonitorLogicDeps, signal: AbortSignal): Promise<SessionMonitorPage> {
  const recentKeys = (deps.getRecentKeys?.() ?? []).slice(0, MONITOR_RECENT_QUERY_LIMIT)
  // 非空最近键通过第四参数传给请求层，空列表保持原有 3 参数签名行为
  if (recentKeys.length > 0) {
    return deps.fetchMonitors(MONITOR_DEFAULT_PAGE, MONITOR_PAGE_SIZE, signal, recentKeys)
  }
  return deps.fetchMonitors(MONITOR_DEFAULT_PAGE, MONITOR_PAGE_SIZE, signal)
}

/**
 * 计算下一次轮询延迟：正常 5 秒，失败后按 10/20/30 秒封顶指数退避。
 *
 * @param consecutiveFailures 连续失败次数
 * @returns 下次延迟毫秒
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function computePollDelay(consecutiveFailures: number): number {
  if (consecutiveFailures <= 0) return MONITOR_POLL_INTERVAL_MS
  const multiplier = HASH_MULTIPLIER ** Math.min(consecutiveFailures, MAX_EXPONENT_GUARD)
  return Math.min(MONITOR_MAX_BACKOFF_MS, MONITOR_POLL_INTERVAL_MS * multiplier)
}

/**
 * 比较两行所有影响展示的字段是否一致（不含对象身份）。
 *
 * @param a 旧行
 * @param b 新行
 * @returns 展示字段完全相等返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isSameMonitorItem(a: SessionMonitorItem, b: SessionMonitorItem): boolean {
  return a.key === b.key && a.kind === b.kind && a.title === b.title && a.status === b.status
    && a.progressText === b.progressText && a.pendingCount === b.pendingCount
    && a.projectId === b.projectId && a.workspaceId === b.workspaceId
    && a.conversationSessionId === b.conversationSessionId && a.taskStartedAt === b.taskStartedAt
    && a.updatedAt === b.updatedAt && a.lastSequence === b.lastSequence && a.stale === b.stale
}

/**
 * 判断补丁是否会改变当前行的字段值。
 *
 * @param row 当前行
 * @param patch 进度补丁
 * @returns 是否存在有效字段变更
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function hasRowPatchChange(row: SessionMonitorItem, patch: ProgressRowPatch): boolean {
  return (patch.status !== undefined && patch.status !== row.status)
    || (patch.progressText !== undefined && patch.progressText !== row.progressText)
    || (patch.pendingCount !== undefined && patch.pendingCount !== row.pendingCount)
    || (patch.stale !== undefined && patch.stale !== row.stale)
}

/**
 * 过滤掉补丁中值为 undefined 的键，避免覆盖已有值。
 *
 * @param patch 原始补丁
 * @returns 仅含有效字段的部分行对象
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function pickDefinedPatch(patch: ProgressRowPatch): Partial<SessionMonitorItem> {
  const out: Partial<SessionMonitorItem> = {}
  if (patch.status !== undefined) out.status = patch.status
  if (patch.progressText !== undefined) out.progressText = patch.progressText
  if (patch.pendingCount !== undefined) out.pendingCount = patch.pendingCount
  if (patch.stale !== undefined) out.stale = patch.stale
  return out
}

/**
 * 创建浏览器默认定时器适配器。
 *
 * @returns 定时器适配器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createBrowserScheduler(): MonitorScheduler {
  return {
    setTimeout: (callback, delayMs) => window.setTimeout(callback, delayMs),
    clearTimeout: (handle) => { if (typeof handle === 'number') window.clearTimeout(handle) },
  }
}

/**
 * 创建浏览器 document.visibilityState 适配器（无 document 环境下默认可见且不订阅）。
 *
 * @returns 可见性源
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createBrowserVisibility(): MonitorVisibilitySource {
  if (typeof document === 'undefined') {
    return { isVisible: () => true, subscribe: () => () => {} }
  }
  return {
    isVisible: () => document.visibilityState !== 'hidden',
    subscribe: (listener) => {
      document.addEventListener('visibilitychange', listener)
      return () => document.removeEventListener('visibilitychange', listener)
    },
  }
}
