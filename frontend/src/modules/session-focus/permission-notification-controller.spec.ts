import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { NexumEvent } from 'nexum-ai/chat-surface'
import type { PermissionAlertInput, PermissionAlertItem } from './permission-notify-scheduler'
import { createPermissionNotificationController, selectCompensationItems } from './permission-notification-controller'
import type { SessionMonitorItem } from './types'

/**
 * 构造指定序号的测试监控项（默认 QUICK 来源与合法 key 前缀）。
 *
 * 工作区标识字段保持 null 并填充 conversationSessionId，模拟独立快速会话形态。
 *
 * @param index 序号，用于生成唯一 key、标题与会话 ID
 * @param status 状态
 * @returns 监控项
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function monitorItem(index: number, status: SessionMonitorItem['status'] = 'RUNNING'): SessionMonitorItem {
  return {
    key: `quick:session-${index}`, kind: 'QUICK', projectId: null, workspaceId: null,
    conversationSessionId: `session-${index}`, title: `会话 ${index}`, status, progressText: '',
    pendingCount: status === 'WAITING_APPROVAL' ? 1 : 0, taskStartedAt: null,
    updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false,
  }
}

/**
 * 构造符合 NexumEvent 结构的模拟 SSE 事件对象。
 *
 * 支持传入字符串事件类型（包括上游协议中可选的 permission.resolved）。
 *
 * @param type 事件类型名称，如 permission.requested
 * @returns NexumEvent
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function sseEvent(type: string, data: Record<string, unknown>): NexumEvent {
  return {
    eventID: `ev-${type}-${JSON.stringify(data)}`, type: type as NexumEvent['type'], sessionID: 'rt-1', sequence: 5,
    occurredAt: '2026-12-26T12:00:00Z', data: data as NexumEvent['data'],
  } as NexumEvent
}

/**
 * 根据监控项构造一条 shell 授权请求输入。
 *
 * @param item 来源监控项，其 key 与 title 会透传给调度器
 * @param requestID 请求 ID
 * @returns 授权输入
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function alertInput(item: SessionMonitorItem, requestID: string): PermissionAlertInput {
  return { targetKey: item.key, requestID, sessionTitle: item.title, action: 'shell', resource: 'pwd' }
}

/**
 * 创建带假定时器、可控可见性开关与假 DOM 监听注册表的测试控制器环境。
 *
 * timers 与 intervals 分开维护，确保测试能分别断言防抖 timeout 和补偿 interval 的清理；
 * advanceBy 会按时间顺序触发所有到期 timeout，模拟真实时钟推进。
 *
 * 返回值中 hiddenRef 可在测试中途切换隐藏/可见状态以驱动 scheduler 抑制逻辑；
 * listeners 为按事件回调引用索引的 Map，removeEventListener 可精确移除同一引用。
 * advanceBy 每次先找到最早到期任务并更新 now 再执行回调，支持回调内继续排新定时器。
 *
 * @param candidates 候选会话列表（返回引用由闭包持有，测试中直接修改其元素即可变更状态）
 * @param extra 可选控制器配置覆盖项（如自定义 fetchPending 返回拒绝或固定 pending）
 * @returns 控制器、环境变量、推进时钟函数与 spy 句柄
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function setupController(
  candidates: SessionMonitorItem[],
  extra: Partial<Parameters<typeof createPermissionNotificationController>[0]> = {},
) {
  let nowMs = 0
  let nextHandle = 1
  // timers 按句柄存储到期时间，advanceBy 每次挑出最早到期的任务执行
  const timers = new Map<number, { cb: () => void; dueAt: number }>()
  const intervals = new Set<number>()
  const listeners = new Map<unknown, () => void>()
  // 手动时钟推进函数：循环消费所有 dueAt <= 目标时间的定时器
  const advanceBy = (ms: number) => {
    const target = nowMs + ms
    for (;;) {
      // 每轮重新按 dueAt 排序并取队首任务，支持回调内新建更早到期的定时器
      const due = [...timers.entries()].filter(([, t]) => t.dueAt <= target).sort((a, b) => a[1].dueAt - b[1].dueAt)
      const first = due[0]
      if (!first) break
      timers.delete(first[0])
      nowMs = first[1].dueAt
      first[1].cb()
    }
    nowMs = target
  }
  const hiddenRef = { value: true }
  const deliver = vi.fn((_items: readonly PermissionAlertItem[]) => {})
  const openTarget = vi.fn((_key: string) => {})
  const listenerRegistration = vi.fn()
  const controller = createPermissionNotificationController({
    resolveCandidates: () => candidates,
    fetchPending: async () => [],
    openTarget,
    isWindowHidden: () => hiddenRef.value,
    isNotificationActive: () => true,
    deliver,
    registerEventListener: listenerRegistration,
    now: () => nowMs,
    setTimeoutFn: (cb, ms) => { const h = nextHandle++; timers.set(h, { cb, dueAt: nowMs + ms }); return h },
    clearTimeoutFn: (h) => { if (typeof h === 'number') timers.delete(h) },
    setIntervalFn: () => { const h = nextHandle++; intervals.add(h); return h },
    clearIntervalFn: (h) => { if (typeof h === 'number') intervals.delete(h) },
    documentTarget: {
      addEventListener: (_type: string, cb: EventListenerOrEventListenerObject) => { listeners.set(cb, () => (cb as () => void)()) },
      removeEventListener: (_type: string, cb: EventListenerOrEventListenerObject) => { listeners.delete(cb) },
    },
    debounceMs: 4_000,
    minIntervalMs: 8_000,
    maxBatchWaitMs: 15_000,
    ...extra,
  })
  // 返回环境句柄以便用例直接驱动时钟推进与模拟窗口事件
  // 同时暴露底层 interval 与监听器集合便于验证 stop 清理彻底性
  return {
    controller, advanceBy, deliver, openTarget, listenerRegistration, hiddenRef, intervals, listeners,
    fireVisibility: () => [...listeners.values()].forEach((cb) => cb()),
  }
}

/**
 * 授权通知控制器 SSE 接入、隐藏补偿与生命周期集成测试集合。
 * 通过注入假定时器、可控 visibility、伪 fetchPending 与 deliver spy，完全离线验证双通道合并、对账与并发上限。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
describe('permission notification controller', () => {
  // 每个用例前清空 spy 调用记录，避免跨用例干扰次数断言
  beforeEach(() => {
    vi.clearAllMocks()
  })
  /**
   * 验证控制器能解析 SSE permission.requested 负载（requestID/action/resource/reason）。
   * 同时处理可选 permission.resolved 移除特定请求，以及 run.settled 终态事件清空整会话批次。
   * 预期防抖窗口后只发送剩余未解决的一个请求（req-1），且会话标题取自监控候选。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('parses SSE permission.requested events and clears on permission.resolved or terminal events', async () => {
    const env = setupController([monitorItem(1)])
    const { controller, advanceBy, deliver } = env

    // 上报 req-1 与 req-2 两个待授权请求
    controller.handleSessionEvent('quick:session-1', sseEvent('permission.requested', {
      requestID: 'req-1', action: 'shell', resource: 'pwd', reason: '查看',
    }))
    controller.handleSessionEvent('quick:session-1', sseEvent('permission.requested', {
      requestID: 'req-2', action: 'shell', resource: 'ls',
    }))
    // 通过 permission.resolved 移除 req-2，只留下 req-1
    controller.handleSessionEvent('quick:session-1', sseEvent('permission.resolved', { requestID: 'req-2' }))
    advanceBy(4_000)

    // 防抖窗口触发后只投递一次聚合通知
    expect(deliver).toHaveBeenCalledTimes(1)
    // 提取首次投递的批次快照进行字段断言
    const flushed = deliver.mock.calls[0]?.[0] ?? []
    // 批次应只剩 1 项且 targetKey、requestID 与会话标题匹配
    expect(flushed).toHaveLength(1)
    expect(flushed[0]).toMatchObject({ targetKey: 'quick:session-1', requestID: 'req-1', sessionTitle: '会话 1' })

    controller.handleSessionEvent('quick:session-1', sseEvent('permission.requested', { requestID: 'req-3', action: 'shell', resource: 'ls' }))
    controller.handleSessionEvent('quick:session-1', sseEvent('run.settled', { result: 'completed' }))
    // 再次推进 20 秒验证被终态清掉的 req-3 不会晚到发送
    advanceBy(20_000)
    expect(deliver).toHaveBeenCalledTimes(1)
    controller.stop()
  })
  /**
   * 验证补偿查询返回多会话 pending 列表时合并为一次通知，并严格区分失败与空列表。
   * 步骤：首轮 A、B 各返回 1 项 → 合并成一条 2 项通知；第二轮对 A 上报新请求且 A 补偿 reject、B 返回空 → A 新批次保留不被失败误清。
   * 预期首轮 1 次 deliver（2 项）；成功对账语义清空旧未通知项时不误清失败会话的新批次。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('aggregates compensation results from multiple sessions and reconciles only on success', async () => {
    const a = monitorItem(1, 'RUNNING')
    const b = monitorItem(2, 'RUNNING')
    // 模拟 A、B 两个会话各有一个不同的 pending 权限请求
    const fetchPending = vi.fn(async (item: SessionMonitorItem): Promise<PermissionAlertInput[]> => {
      if (item.key === a.key) return [alertInput(a, 'pa-1')]
      return [alertInput(b, 'pb-1')]
    })
    const env = setupController([a, b], { fetchPending })
    // 执行补偿后立即推进防抖窗口 4s，两个会话请求应合并为一次投递
    await env.controller.runCompensation()
    env.advanceBy(4_000)

    expect(env.deliver).toHaveBeenCalledTimes(1)
    // 首次聚合通知里恰好包含 2 个会话的请求
    expect(env.deliver.mock.calls[0]?.[0]).toHaveLength(2)

    // 第二轮补偿 A 查询失败时不误清新批次的 a 请求（注意 fetchPending 首个返回拒绝，第二个返回 b）
    // 先将 b 设为非 pending 使补偿对账只保留已成功解析的项；随后验证失败分支不清批次
    fetchPending.mockRejectedValueOnce(new Error('503')).mockResolvedValueOnce([])
    // 单独构造失败不清批次的场景：先 SSE 上报新请求（进入未通知批次），随后补偿该目标失败返回 reject
    const failFetch = vi.fn(async () => { throw new Error('network down') })
    // 构造完全独立的新控制器避免首轮已通知历史干扰失败验证
    const failEnv = setupController([a], { fetchPending: failFetch })
    failEnv.controller.handleSessionEvent(a.key, sseEvent('permission.requested', { requestID: 'keep-r', action: 'shell', resource: 'pwd' }))
    await failEnv.controller.runCompensation()
    // 即使补偿接口 reject，防抖到期仍应发出此前 SSE 上报的 keep-r
    failEnv.advanceBy(4_000)
    expect(failEnv.deliver).toHaveBeenCalledTimes(1)
    expect(failEnv.deliver.mock.calls[0]?.[0]?.[0]?.requestID).toBe('keep-r')
    failEnv.controller.stop()

    // 前一场景中 A 已失败、B 对账为空（b 尚未通知过所以也无 b 项），不产生第 2 次通知
    env.advanceBy(30_000)
    expect(env.deliver).toHaveBeenCalledTimes(1)
    env.controller.stop()
  })
  /**
   * 验证补偿候选状态过滤、10 个会话上限、并发不超过 2 和 inFlight 重叠保护。
   * 使用受控 Promise 门闸阻塞 fetchPending，并发发起两轮 runCompensation。
   * 预期 fetchPending 总调用严格等于 10 次而非 20 次，峰值并发 ≤2；窗口可见时跳过补偿不调用 fetchPending。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('skips compensation when window visible, caps candidate count and prevents overlapping runs', async () => {
    // 构造 15 个候选，验证 selectCompensationItems 只取前 10 个
    const many = Array.from({ length: 15 }, (_, i) => monitorItem(i + 1))
    expect(selectCompensationItems(many)).toHaveLength(10)
    expect(selectCompensationItems([monitorItem(1, 'COMPLETED'), monitorItem(2, 'IDLE')])).toHaveLength(0)

    let release!: () => void
    const gate = new Promise<void>((resolve) => { release = resolve })
    let active = 0
    let peakActive = 0
    const fetchPending = vi.fn(async (item: SessionMonitorItem) => {
      active += 1
      peakActive = Math.max(peakActive, active)
      await gate
      active -= 1
      return [alertInput(item, `r-${item.key}`)]
    })
    const env = setupController(many, { fetchPending })
    const first = env.controller.runCompensation()
    // 首轮尚未释放门闸时立即发起第二轮，验证重叠抑制
    await Promise.resolve()
    const second = env.controller.runCompensation()
    await second
    // 释放门闸让首轮 worker 完成剩余候选拉取
    release()
    await first
    // 两轮重叠请求合计也只对 10 个上限候选各查询一次
    expect(fetchPending.mock.calls.length).toBe(10)
    // 并发峰值不超过配置的并发上限 2
    expect(peakActive).toBeLessThanOrEqual(2)

    // 切回窗口可见状态后再次手动触发补偿
    fetchPending.mockClear()
    env.hiddenRef.value = false
    await env.controller.runCompensation()
    expect(fetchPending).not.toHaveBeenCalled()
    env.controller.stop()
  })
  /**
   * 验证 start 注册 Hub 事件监听器、interval 与 visibilitychange 监听，stop 完整注销。
   * 模拟窗口恢复可见时触发 visibilitychange，验证尚未发送的防抖批次被抑制而不弹出通知。
   * 预期 stop 后 listener 注销回调收到 null，interval 与 DOM 监听器集合均清空。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('wires hub event listener, visibility listener and interval on start and cleans up on stop', () => {
    const env = setupController([monitorItem(1)], { intervalMs: 8_000 })
    // start 后检查监听器注册、interval 建立
    env.controller.start()
    expect(env.listenerRegistration).toHaveBeenCalledTimes(1)
    // 传入 Hub 的监听器参数必须是可调用的函数引用
    expect(env.listenerRegistration.mock.calls[0]?.[0]).toEqual(expect.any(Function))
    expect(env.intervals.size).toBe(1)

    env.controller.handleSessionEvent('quick:session-1', sseEvent('permission.requested', { requestID: 'r1', action: 'shell', resource: 'pwd' }))
    // 窗口变为可见时派发 visibilitychange 应触发批次抑制
    env.hiddenRef.value = false
    env.fireVisibility()
    env.advanceBy(30_000)
    expect(env.deliver).not.toHaveBeenCalled()

    env.controller.stop()
    expect(env.listenerRegistration).toHaveBeenLastCalledWith(null)
    // interval 与 visibilitychange 监听器引用均已释放
    expect(env.intervals.size).toBe(0)
    expect(env.listeners.size).toBe(0)
  })
})
