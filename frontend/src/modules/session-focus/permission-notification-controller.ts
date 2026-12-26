import type { NexumEvent } from 'nexum-ai/chat-surface'
import { getSystemNotificationPermission, isSystemNotificationEnabled } from '@/utils/system-notify'
import { PERMISSION_COMPENSATION_CONCURRENCY, PERMISSION_COMPENSATION_INTERVAL_MS } from './constants'
import {
  buildSseAlertInput,
  createDefaultFetchPending,
  createDefaultPermissionDeliver,
  readPermissionRequestId,
  runBoundedPool,
  runSingleCompensation,
  selectCompensationItems,
} from './permission-notification-compensation'
import { createPermissionNotificationScheduler, type PermissionAlertInput, type PermissionAlertItem } from './permission-notify-scheduler'
import { setProgressHubSessionEventListener } from './progress-hub-runtime'
import type { SessionMonitorItem } from './types'

export { selectCompensationItems }

/**
 * 窗口隐藏授权确认通知控制器接口。
 * start 负责注册事件旁路与定时器；stop 释放全部资源且不可复用；
 * handleSessionEvent 处理 SSE 事件；runCompensation 主动触发一轮 pending 对账。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export interface PermissionNotificationController {
  readonly start: () => void
  readonly stop: () => void
  readonly handleSessionEvent: (targetKey: string, event: NexumEvent) => void
  readonly runCompensation: () => Promise<void>
}

type EventListenerRegistration = (listener: ((targetKey: string, event: NexumEvent) => void) | null) => void

/**
 * 授权通知控制器可配置项。
 * resolveCandidates 提供候选会话集合；openTarget 在通知被点击时打开对应目标；
 * fetchPending、deliver、isWindowHidden、定时器与 documentTarget 均可注入替身用于纯离线单测。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export interface PermissionNotificationControllerOptions {
  readonly resolveCandidates: () => SessionMonitorItem[]
  readonly openTarget: (targetKey: string) => void
  readonly fetchPending?: (item: SessionMonitorItem) => Promise<PermissionAlertInput[]>
  readonly isWindowHidden?: () => boolean
  readonly isNotificationActive?: () => boolean
  readonly deliver?: (items: readonly PermissionAlertItem[]) => void
  readonly registerEventListener?: EventListenerRegistration
  readonly intervalMs?: number
  readonly debounceMs?: number
  readonly minIntervalMs?: number
  readonly maxBatchWaitMs?: number
  readonly now?: () => number
  readonly setTimeoutFn?: (cb: () => void, ms: number) => unknown
  readonly clearTimeoutFn?: (handle: unknown) => void
  readonly setIntervalFn?: (cb: () => void, ms: number) => unknown
  readonly clearIntervalFn?: (handle: unknown) => void
  readonly documentTarget?: Pick<Document, 'addEventListener' | 'removeEventListener'> | undefined
}

/** 会话运行结束或失败等终态事件集合（触发清空对应会话待通知批次）。 */
const TERMINAL_SESSION_EVENT_TYPES = new Set<string>([
  'run.settled', 'run.completed', 'session.completed',
  'run.failed', 'session.failed', 'run.cancelled', 'session.cancelled',
])

/**
 * 创建窗口隐藏授权确认通知控制器，串联 SSE 事件、定时补偿、防抖聚合与点击跳转。
 *
 * @param options 目标候选解析、抽屉打开回调及可注入副作用端口
 * @returns 控制器生命周期与事件处理方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createPermissionNotificationController(
  options: PermissionNotificationControllerOptions,
): PermissionNotificationController {
  // 统一时钟来源，默认 Date.now，单测可注入虚拟时钟
  const now = options.now ?? (() => Date.now())
  // 窗口可见性判断允许外部覆盖，避免测试直接改写全局 document
  const isWindowHidden = options.isWindowHidden ?? defaultIsWindowHidden
  // 通知激活检查包含平台开关与浏览器 granted 权限
  const isNotificationActive = options.isNotificationActive ?? defaultIsNotificationActive
  // 默认注册到共享进度 Hub 的事件旁路监听器槽位
  const registerListener = options.registerEventListener
    ?? ((listener: ((key: string, ev: NexumEvent) => void) | null) => setProgressHubSessionEventListener(listener))
  // 非浏览器环境 document 不存在时安全降级为 undefined 不绑定监听
  const docTarget = options.documentTarget !== undefined
    ? options.documentTarget
    : (typeof document !== 'undefined' ? document : undefined)
  // 默认拉取器内部自带工作区 Runtime sessionId 60s 缓存
  const fetchPending = options.fetchPending ?? createDefaultFetchPending(now)
  const deliver = options.deliver ?? createDefaultPermissionDeliver(options.openTarget)

  // 生命周期与并发重叠保护标志
  let started = false
  let disposed = false
  let inFlight = false
  let intervalHandle: unknown = null
  // 创建底层去重防抖调度器，仅把定时参数与钩子透传给纯调度核心
  // 下方三个可选时间阈值仅在显式传入时才覆盖调度器默认常量
  const scheduler = createPermissionNotificationScheduler({
    // 调度器时钟与定时器接口复用控制器注入的同名端口
    now,
    setTimer: options.setTimeoutFn ?? ((cb, ms) => globalThis.setTimeout(cb, ms)),
    clearTimer: options.clearTimeoutFn ?? ((handle) => globalThis.clearTimeout(handle as number)),
    isWindowHidden,
    onFlush: (items) => deliver(items),
    ...(options.debounceMs !== undefined ? { debounceMs: options.debounceMs } : {}),
    ...(options.minIntervalMs !== undefined ? { minIntervalMs: options.minIntervalMs } : {}),
    ...(options.maxBatchWaitMs !== undefined ? { maxBatchWaitMs: options.maxBatchWaitMs } : {}),
  })
  // 补偿周期定时器单独使用 interval 接口，便于与防抖 timeout 区分清理
  const setIntervalFn = options.setIntervalFn ?? ((cb, ms) => globalThis.setInterval(cb, ms))
  const clearIntervalFn = options.clearIntervalFn ?? ((handle) => globalThis.clearInterval(handle as number))

  /**
   * 处理窗口可见性切换：可见时抑制批次，隐藏时立即触发一次补偿。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function onVisibilityChange(): void {
    // visibilitychange 同时服务于两个方向：回到前台清空待发队列，切到后台立即补偿
    // 窗口恢复可见时立即抑制尚未发出的批次，隐藏时立即补偿一次已有 pending
    if (!isWindowHidden()) scheduler.dismissBatch()
    else void runCompensation()
  }

  /**
   * 执行一轮隐藏态 pending 补偿（有 inFlight 重叠保护，防止上一轮未完成时重复并发拉取）。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  async function runCompensation(): Promise<void> {
    // 已在执行、已销毁、窗口可见或通知未开启时跳过本轮补偿
    if (disposed || inFlight || !isWindowHidden() || !isNotificationActive()) return
    // 进入临界区前设置互斥标志，循环内按固定并发上限消费候选
    inFlight = true
    try {
      // 每次执行时实时拉取最新候选列表，过滤非活跃状态并封顶 10 个
      const items = selectCompensationItems(options.resolveCandidates())
      await runBoundedPool(items, PERMISSION_COMPENSATION_CONCURRENCY, async (item) => {
        await runSingleCompensation(item, fetchPending, scheduler.reconcileTarget)
      })
    } finally {
      inFlight = false
    }
  }

  /**
   * 处理 Hub 旁路传来的会话 SSE 事件（授权请求/可选 resolved/终态事件）。
   *
   * @param targetKey 会话目标稳定键
   * @param event Nexum 运行时事件
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function handleSessionEvent(targetKey: string, event: NexumEvent): void {
    if (disposed || !targetKey) return
    // 显式转为 string 兼容上游协议扩展但 TS 联合类型暂未声明的事件名
    const eventType: string = event.type
    // SSE 授权请求事件解析 requestID 并交给调度器去重合并
    if (eventType === 'permission.requested') {
      // requestID 缺失时静默忽略脏事件，不进入调度器
      const requestID = readPermissionRequestId(event.data)
      // 从候选池查会话标题作为通知标题，找不到时回退用 targetKey
      const title = options.resolveCandidates().find((row) => row.key === targetKey)?.title || targetKey
      if (requestID) scheduler.report(buildSseAlertInput(targetKey, event.data, requestID, title))
      return
    }
    // 若上游推送了 permission.resolved 则立即移除对应请求；终态事件清空该目标批次
    if (eventType === 'permission.resolved') {
      const requestID = readPermissionRequestId(event.data)
      // 只在能解析出 requestID 时移除精确项，避免误删其它请求
      if (requestID) scheduler.removeRequest(targetKey, requestID)
      return
    }
    // 会话运行终态事件意味着工具执行链路已结束，清理该会话残余待通知项
    if (TERMINAL_SESSION_EVENT_TYPES.has(eventType)) scheduler.clearTarget(targetKey)
  }

  /**
   * 启动控制器：注册 Hub 事件旁路、窗口可见性监听与周期补偿定时器。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function start(): void {
    // started 防止重复注册 interval，disposed 防止已销毁实例被重新激活
    if (started || disposed) return
    started = true
    // 将控制器事件处理方法注册为 Hub 旁路监听器，SSE permission.requested 由此流入
    registerListener(handleSessionEvent)
    docTarget?.addEventListener('visibilitychange', onVisibilityChange)
    const intervalMs = options.intervalMs && options.intervalMs > 0 ? options.intervalMs : PERMISSION_COMPENSATION_INTERVAL_MS
    // 挂接周期补偿 interval，同时首次启动若已隐藏立即补偿一轮
    intervalHandle = setIntervalFn(() => { void runCompensation() }, intervalMs)
    // 启动时若当前已是隐藏窗口立即做一轮补偿，覆盖初次进入即挂后台的场景
    void runCompensation()
  }

  /**
   * 停止并销毁控制器：清理定时器、DOM 监听、Hub 旁路注册与调度器内部集合。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  function stop(): void {
    if (disposed) return
    disposed = true
    started = false
    // 仅在 interval 已建立时清理并复位句柄
    if (intervalHandle !== null) clearIntervalFn(intervalHandle)
    intervalHandle = null
    // 移除 visibilitychange 监听，确保卸载后不再触发补偿或抑制逻辑
    docTarget?.removeEventListener('visibilitychange', onVisibilityChange)
    // 注销 Hub 旁路监听器并销毁底层防抖调度器，释放全部闭包引用
    registerListener(null)
    scheduler.dispose()
  }

  return { start, stop, handleSessionEvent, runCompensation }
}

/**
 * 默认窗口隐藏判定：visibilityState 非 visible（即 hidden/prerender 等不可见态）。
 *
 * @returns 窗口隐藏时返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function defaultIsWindowHidden(): boolean {
  return typeof document !== 'undefined' && document.visibilityState !== 'visible'
}

/**
 * 默认通知激活判定：既有系统通知开关已开启且浏览器权限为 granted。
 *
 * @returns 可发送系统通知时返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function defaultIsNotificationActive(): boolean {
  return isSystemNotificationEnabled() && getSystemNotificationPermission() === 'granted'
}
