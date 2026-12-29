import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createSessionMonitorLogic, mergeMonitorItems, type MonitorLogicDeps } from './monitor.store'
import { MONITOR_RECENT_QUERY_LIMIT } from './constants'
import type { SessionMonitorItem, SessionMonitorPage } from './types'

function sampleItem(key: string, title: string, overrides: Partial<SessionMonitorItem> = {}): SessionMonitorItem {
  return {
    key, kind: key.startsWith('workspace:') ? 'WORKSPACE' : 'QUICK',
    projectId: key.startsWith('workspace:') ? 'p1' : null,
    workspaceId: key.startsWith('workspace:') ? key.slice(10) : null,
    conversationSessionId: key.startsWith('quick:') ? key.slice(6) : null,
    title, status: 'RUNNING', progressText: '运行中', pendingCount: 0,
    taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false, ...overrides,
  }
}

function pageOf(items: SessionMonitorItem[]): SessionMonitorPage {
  return { items, page: 0, pageSize: 10, hasNext: false }
}

function createFakeScheduler() {
  let nextId = 1
  const timers = new Map<number, { cb: () => void; ms: number }>()
  return {
    scheduler: {
      setTimeout: (cb: () => void, ms: number) => {
        const id = nextId++
        timers.set(id, { cb, ms })
        return id
      },
      clearTimeout: (handle: unknown) => {
        if (typeof handle === 'number') timers.delete(handle)
      },
    },
    delays: () => Array.from(timers.values()).map((t) => t.ms),
    fireAll: () => {
      const all = Array.from(timers.values())
      timers.clear()
      all.forEach((t) => t.cb())
    },
  }
}

function deferredPage() {
  let resolve!: (value: SessionMonitorPage) => void
  let reject!: (reason?: unknown) => void
  const promise = new Promise<SessionMonitorPage>((res, rej) => { resolve = res; reject = rej })
  return { promise, resolve, reject }
}

describe('session monitor store logic', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('merges rows by stable key keeping unchanged object references and caps at 10 items', async () => {
    const current = [sampleItem('quick:a', 'A'), sampleItem('quick:b', 'B')]
    const incoming = [sampleItem('quick:b', 'B'), sampleItem('quick:a', 'A2'), ...Array.from({ length: 10 }, (_, i) => sampleItem(`quick:extra${i}`, `E${i}`))]
    const merged = mergeMonitorItems(current, incoming)

    expect(merged).toHaveLength(10)
    expect(merged[0]).toBe(current[1])
    expect(merged[1]).not.toBe(current[0])
  })

  it('start fetches top 10 page and pauses polling while document hidden then refreshes immediately on visible', async () => {
    const fakeTimer = createFakeScheduler()
    let visible = true
    let visibilityListener: () => void = () => {}
    const fetchMonitors = vi.fn(async () => pageOf(Array.from({ length: 12 }, (_, i) => sampleItem(`quick:k${i}`, `t${i}`))))
    const deps: MonitorLogicDeps = {
      fetchMonitors,
      scheduler: fakeTimer.scheduler,
      visibility: {
        isVisible: () => visible,
        subscribe: (listener) => { visibilityListener = listener; return () => {} },
      },
    }
    const logic = createSessionMonitorLogic(deps)
    logic.start()
    await flushPromises()

    expect(fetchMonitors).toHaveBeenCalledWith(0, 10, expect.any(AbortSignal))
    expect(logic.items.value).toHaveLength(10)
    expect(fakeTimer.delays()).toEqual([5000])

    visible = false
    visibilityListener()
    fakeTimer.fireAll()
    await flushPromises()
    expect(fetchMonitors).toHaveBeenCalledTimes(1)

    visible = true
    visibilityListener()
    await flushPromises()
    expect(fetchMonitors).toHaveBeenCalledTimes(2)
    logic.stop()
    expect(fakeTimer.delays()).toEqual([])
  })

  it('ignores stale out-of-order responses without clearing previous list during slow refresh', async () => {
    const fakeTimer = createFakeScheduler()
    const d1 = deferredPage()
    const d2 = deferredPage()
    const fetchMonitors = vi.fn().mockReturnValueOnce(d1.promise).mockReturnValueOnce(d2.promise)
    const logic = createSessionMonitorLogic({ fetchMonitors, scheduler: fakeTimer.scheduler })

    const first = logic.refreshNow()
    const second = logic.refreshNow()
    expect(logic.refreshing.value).toBe(true)

    d2.resolve(pageOf([sampleItem('quick:new', 'new-title')]))
    await second
    d1.resolve(pageOf([sampleItem('quick:old', 'old-title')]))
    await first
    await flushPromises()

    expect(logic.items.value).toHaveLength(1)
    expect(logic.items.value[0]?.title).toBe('new-title')
    expect(fakeTimer.delays()).toEqual([])
  })

  it('keeps old list reference on failure and backs off 10s, 20s, capped at 30s, resetting after success', async () => {
    const fakeTimer = createFakeScheduler()
    const fetchMonitors = vi.fn()
      .mockResolvedValueOnce(pageOf([sampleItem('quick:a', 'A')]))
      .mockRejectedValueOnce(new Error('net1'))
      .mockRejectedValueOnce(new Error('net2'))
      .mockRejectedValueOnce(new Error('net3'))
      .mockRejectedValueOnce(new Error('net4'))
      .mockResolvedValueOnce(pageOf([sampleItem('quick:a', 'A')]))
    const logic = createSessionMonitorLogic({ fetchMonitors, scheduler: fakeTimer.scheduler })

    logic.start()
    await flushPromises()
    const before = logic.items.value
    expect(await logic.refreshNow()).toBe(false)
    expect(logic.items.value).toBe(before)
    expect(fakeTimer.delays()).toEqual([10000])

    await logic.refreshNow()
    expect(fakeTimer.delays()).toEqual([20000])
    await logic.refreshNow()
    expect(fakeTimer.delays()).toEqual([30000])
    await logic.refreshNow()
    expect(fakeTimer.delays()).toEqual([30000])
    await logic.refreshNow()
    expect(fakeTimer.delays()).toEqual([5000])
    expect(logic.errorMessage.value).toBe('')
  })

  it('applies live progress patches only to matching key without touching other rows or redundant patches', async () => {
    const a = sampleItem('quick:a', 'A')
    const b = sampleItem('quick:b', 'B')
    const logic = createSessionMonitorLogic({ fetchMonitors: async () => pageOf([a, b]) })
    await logic.refreshNow()
    const before = logic.items.value

    logic.applyProgressPatch('quick:a', { status: 'RUNNING', progressText: '运行中', stale: false })
    expect(logic.items.value).toBe(before)

    logic.applyProgressPatch('quick:a', { status: 'WAITING_APPROVAL', progressText: '待审批', pendingCount: 1 })
    expect(logic.items.value[0]?.status).toBe('WAITING_APPROVAL')
    expect(logic.items.value[1]).toBe(b)
  })

  it('passes bounded recent query keys, commits recentItems and resolves via findMonitorItem', async () => {
    const providerKeys = Array.from({ length: 14 }, (_, i) => `quick:r${i}`)
    const recentRow = sampleItem('quick:r0', '最近行')
    const fetchMonitors = vi.fn(async () => ({
      items: [sampleItem('quick:main', '主列表行')], page: 0, pageSize: 10, hasNext: false, recentItems: [recentRow],
    }))
    const logic = createSessionMonitorLogic({ fetchMonitors, getRecentKeys: () => providerKeys })

    await expect(logic.refreshNow()).resolves.toBe(true)
    expect(fetchMonitors).toHaveBeenCalledWith(
      0, 10, expect.any(AbortSignal), providerKeys.slice(0, MONITOR_RECENT_QUERY_LIMIT),
    )
    expect(logic.recentItems.value).toHaveLength(1)
    expect(logic.findMonitorItem('quick:r0')).toBe(logic.recentItems.value[0])
    expect(logic.findMonitorItem('quick:main')?.title).toBe('主列表行')
    expect(logic.findMonitorItem('quick:missing')).toBeUndefined()
    logic.reset()
    expect(logic.recentItems.value).toEqual([])
  })


  it('coalesces concurrent refreshCoalesced calls into one request and allows next round after settle', async () => {
    const d1 = deferredPage()
    const fetchMonitors = vi.fn()
      .mockReturnValueOnce(d1.promise)
      .mockResolvedValueOnce(pageOf([sampleItem('quick:b', 'B')]))
    const logic = createSessionMonitorLogic({ fetchMonitors, scheduler: createFakeScheduler().scheduler })

    const first = logic.refreshCoalesced()
    const second = logic.refreshCoalesced()
    expect(fetchMonitors).toHaveBeenCalledTimes(1)
    d1.resolve(pageOf([sampleItem('quick:a', 'A')]))
    await expect(Promise.all([first, second])).resolves.toEqual([true, true])

    await expect(logic.refreshCoalesced()).resolves.toBe(true)
    expect(fetchMonitors).toHaveBeenCalledTimes(2)
    logic.stop()
  })
})
