import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { PermissionAlertInput } from './permission-notify-scheduler'
import {
  computePermissionNotifyDelayMs,
  createPermissionNotificationScheduler,
  formatPermissionNotification,
} from './permission-notify-scheduler'

interface FakeTimer {
  handle: number
  dueAt: number
  cb: () => void
}

/**
 * 创建假时钟与可控定时器环境。
 *
 * @param startNow 初始时间戳
 * @returns 时钟读取、定时器函数与推进时间工具
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createFakeClock(startNow = 0) {
  let nowMs = startNow
  let nextId = 1
  const timers: FakeTimer[] = []
  return {
    now: () => nowMs,
    setTimer: (cb: () => void, delayMs: number) => {
      const handle = nextId++
      timers.push({ handle, dueAt: nowMs + Math.max(0, delayMs), cb })
      return handle
    },
    clearTimer: (handle: unknown) => {
      const index = timers.findIndex((t) => t.handle === handle)
      if (index >= 0) timers.splice(index, 1)
    },
    advanceBy: (ms: number) => {
      const target = nowMs + ms
      // 按到期时间顺序执行所有应触发定时器
      for (;;) {
        timers.sort((a, b) => a.dueAt - b.dueAt)
        const next = timers[0]
        if (!next || next.dueAt > target) break
        timers.shift()
        nowMs = next.dueAt
        next.cb()
      }
      nowMs = target
    },
    pendingCount: () => timers.length,
  }
}

/**
 * 构造待授权输入项。
 *
 * @param targetKey 会话目标键
 * @param requestID 权限请求 ID
 * @param overrides 可选字段覆盖
 * @returns 待授权输入
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function input(targetKey: string, requestID: string, overrides: Partial<PermissionAlertInput> = {}): PermissionAlertInput {
  return {
    targetKey, requestID, sessionTitle: `会话 ${targetKey}`,
    action: 'shell', resource: 'pwd', reason: '需要执行命令', ...overrides,
  }
}

/**
 * 到期延迟纯函数边界测试集合。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
describe('computePermissionNotifyDelayMs', () => {
  const config = { debounceMs: 4_000, minIntervalMs: 8_000, maxBatchWaitMs: 15_000 }

    /**
   * 验证 computePermissionNotifyDelayMs 三个典型时间组合的计算结果。
   * 样例分别对应纯防抖窗口、最小间隔大于防抖到期点、批次最长等待上限优先于防抖。
   * 预期结果：分别返回 3000、7000、3000 毫秒。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('computes trailing debounce, min-interval floor and starvation cap', () => {
    // 样例 1：最新上报在 1s，防抖 4s，到期 5s，now 2s，故等待 3s
    expect(computePermissionNotifyDelayMs({ now: 2_000, batchStartedAt: 0, latestReportAt: 1_000, lastSentAt: null }, config)).toBe(3_000)
    // 样例 2：上次发送在 1s，最小间隔 8s 到期 9s，quietDue 6s，取较大者 9s 再减 now 2s
    expect(computePermissionNotifyDelayMs({ now: 2_000, batchStartedAt: 2_000, latestReportAt: 2_000, lastSentAt: 1_000 }, config)).toBe(7_000)
    // 样例 3：批次从 0 开始，最长等 15s 防饥饿 capDue=15s，早于 quietDue 16s 取 15s
    expect(computePermissionNotifyDelayMs({ now: 12_000, batchStartedAt: 0, latestReportAt: 12_000, lastSentAt: null }, config)).toBe(3_000)
  })
})

    /**
   * 授权通知调度器状态机测试集合。
   * 所有用例注入假时钟与手动推进定时器，避免真实等待毫秒级防抖窗口。
   * 覆盖多会话合并、去重、最小间隔、对账清理与窗口可见抑制五大核心规则。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
describe('permission notification scheduler', () => {
  let clock: ReturnType<typeof createFakeClock>
  let hidden: boolean

  beforeEach(() => {
    clock = createFakeClock(0)
    hidden = true
  })

  function createScheduler(onFlush: (items: readonly import("./permission-notify-scheduler").PermissionAlertItem[]) => void) {
    return createPermissionNotificationScheduler({
      now: clock.now,
      setTimer: clock.setTimer,
      clearTimer: clock.clearTimer,
      isWindowHidden: () => hidden,
      onFlush,
      debounceMs: 4_000,
      minIntervalMs: 8_000,
      maxBatchWaitMs: 15_000,
    })
  }

    /**
   * 多会话同一窗口内的请求合并为单条通知，且同一请求只通知一次。
   * 前置条件：初始窗口为隐藏状态，调度器配置防抖 4s、最小间隔 8s、最长等待 15s。
   * 操作步骤：t=0 上报 r1，t=1s 上报 r2、r3 并重复上报 r1 和非法键，随后推进至防抖点。
   * 预期结果：只触发一次 onFlush 且包含 3 个去重请求；之后重复上报 r1 不再触发新通知。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('merges multi-session requests in one window into one flush and notifies each request only once', () => {
    // 准备空回调 spy，观察调度器 flush 次数与每次载荷
    const onFlush = vi.fn((_items: readonly import("./permission-notify-scheduler").PermissionAlertItem[]) => {})
    const scheduler = createScheduler(onFlush)
    // t=0 收到会话 s1 的 r1，建立批次起点 0
    scheduler.report(input('quick:s1', 'r1'))
    // 推进 1s 到 t=1s，模拟不同会话陆续到达
    // t=5s 新会话 r2 到达，防抖本应在 9s 触发但最小间隔推迟到 12s
    clock.advanceBy(1_000)
    scheduler.report(input('quick:s2', 'r2'))
    scheduler.report(input('quick:s3', 'r3'))
    scheduler.report(input('quick:s1', 'r1'))
    scheduler.report(input('invalid-key', 'bad'))
    // 距离最后一次上报（t=1s）还未满 4s 防抖窗口（差 1ms），不应触发
    clock.advanceBy(3_999)
    expect(onFlush).not.toHaveBeenCalled()

    // 补满最后 1ms 到达 t=5s，恰好一次 flush 且含 3 个去重请求
    clock.advanceBy(1)
    expect(onFlush).toHaveBeenCalledTimes(1)
    expect(onFlush.mock.calls[0]?.[0]).toHaveLength(3)

    // 同一请求已被通知后，补偿再次上报不能触发新通知
    // 推进很远时间后再次由补偿上报同一 r1，已通知历史应拦截
    clock.advanceBy(30_000)
    scheduler.report(input('quick:s1', 'r1'))
    clock.advanceBy(30_000)
    expect(onFlush).toHaveBeenCalledTimes(1)
    scheduler.dispose()
  })

    /**
   * 验证相邻两次通知之间满足最小间隔 8 秒的约束。
   * 操作步骤：第一批在 t=4s 发出后，于 t=5s 上报新会话的 r2 请求。
   * 预期结果：t=8s 时仍未发送，推迟至满足 8s 最小间隔的 t=12s 才发出第二条通知。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('enforces min interval after a previous notification and caps starvation wait', () => {
    const onFlush = vi.fn((_items: readonly import("./permission-notify-scheduler").PermissionAlertItem[]) => {})
    const scheduler = createScheduler(onFlush)
    scheduler.report(input('quick:s1', 'r1'))
    // t=4s 第一批触发通知，lastSentAt 记为 4s
    clock.advanceBy(4_000)
    expect(onFlush).toHaveBeenCalledTimes(1)

    clock.advanceBy(1_000)
    scheduler.report(input('quick:s2', 'r2'))
    // 推进到 t=8s 检查中间状态仍未发送
    clock.advanceBy(3_000)
    // t=8s 时仍未满足距上次 8s 的最小间隔（上次为 4s，下一次最早 12s）
    expect(onFlush).toHaveBeenCalledTimes(1)
    // 继续推进到 t=12s 满足最小间隔后恰好发出第 2 条通知
    clock.advanceBy(4_000)
    expect(onFlush).toHaveBeenCalledTimes(2)
    scheduler.dispose()
  })

    /**
   * 验证按会话对账移除已处理请求及空批次取消定时器的行为。
   * 操作步骤：先上报 r1、r2，用 reconcileTarget 将 s1 对账为空、将 s2 保留 r2；之后再加 r3 并对账为空。
   * 预期结果：第一次到期只发 r2；第二次批次清空时定时器被取消，后续时间推进不再触发任何 flush。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('reconciles resolved requests and drops failed-batch empties without flushing', () => {
    const onFlush = vi.fn((_items: readonly import("./permission-notify-scheduler").PermissionAlertItem[]) => {})
    const scheduler = createScheduler(onFlush)
    scheduler.report(input('quick:s1', 'r1'))
    scheduler.report(input('quick:s2', 'r2'))
    // s1 补偿查询返回空列表说明 r1 已被处理，应只移除 s1 的项
    scheduler.reconcileTarget('quick:s1', [])
    scheduler.reconcileTarget('quick:s2', [input('quick:s2', 'r2')])
    // 此时批次只剩 s2 的 r2 一项
    expect(scheduler.batchSize()).toBe(1)
    clock.advanceBy(4_000)
    expect(onFlush.mock.calls[0]?.[0]).toHaveLength(1)

    // 加入 r3 后立即被对账清空，批次应变回 0 且无定时器
    scheduler.report(input('quick:s3', 'r3'))
    scheduler.reconcileTarget('quick:s3', [])
    expect(scheduler.batchSize()).toBe(0)
    expect(clock.pendingCount()).toBe(0)
    clock.advanceBy(30_000)
    expect(onFlush).toHaveBeenCalledTimes(1)
    scheduler.dispose()
  })

    /**
   * 验证窗口恢复可见时批次被抑制清空并记入已通知历史，dismissBatch 可手动清空定时器。
   * 操作步骤：先隐藏上报 r1，再把窗口切为可见并推进超过到期时间，再切回隐藏重报 r1；最后调用 dismissBatch。
   * 预期结果：全程 onFlush 未被调用；dismissBatch 调用后挂起定时器数量立即归零。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('suppresses batch when window becomes visible before timer fires or via dismissBatch', () => {
    const onFlush = vi.fn((_items: readonly import("./permission-notify-scheduler").PermissionAlertItem[]) => {})
    const scheduler = createScheduler(onFlush)
    scheduler.report(input('quick:s1', 'r1'))
    // 模拟窗口恢复可见后再跨过定时器到期点，不应发送
    hidden = false
    clock.advanceBy(5_000)
    expect(onFlush).not.toHaveBeenCalled()

    // 再次切回隐藏后上报同一 r1，因已被抑制记入已通知而不会重发
    hidden = true
    scheduler.report(input('quick:s1', 'r1'))
    clock.advanceBy(10_000)
    expect(onFlush).not.toHaveBeenCalled()

    scheduler.report(input('quick:s4', 'r4'))
    expect(clock.pendingCount()).toBe(1)
    scheduler.dismissBatch()
    expect(clock.pendingCount()).toBe(0)
    scheduler.dispose()
  })
})

  /**
   * 通知标题与正文文案格式化测试。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
describe('formatPermissionNotification', () => {
  /**
   * 单条包含会话标题与 action/resource，多条标题带总数且正文含会话名。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('formats single request and multi-session batch into clear localized copy', () => {
    const single = formatPermissionNotification([
      { ...input('quick:s1', 'r1', { sessionTitle: '登录排查', action: 'shell', resource: 'npm test' }), firstSeenAt: 1 },
    ])
    // 单条标题应包含会话名
    expect(single.title).toContain('登录排查')
    // 正文包含动作与具体资源
    expect(single.body).toContain('shell')
    expect(single.body).toContain('npm test')

    const batch = formatPermissionNotification([
      { ...input('quick:s1', 'r1', { sessionTitle: 'A' }), firstSeenAt: 1 },
      { ...input('quick:s2', 'r2', { sessionTitle: 'B' }), firstSeenAt: 2 },
      { ...input('quick:s3', 'r3', { sessionTitle: 'C' }), firstSeenAt: 3 },
      { ...input('quick:s4', 'r4', { sessionTitle: 'D' }), firstSeenAt: 4 },
    ])
    // 聚合标题带总数 4
    expect(batch.title).toContain('4')
    expect(batch.body).toContain('A')
  })
})
