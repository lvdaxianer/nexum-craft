import { flushPromises } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter, ChatEventSubscription, NexumEvent } from 'nexum-ai/chat-surface'
import { createSessionProgressHub, mapProgressEventToPatch, type ProgressRowPatch } from './progress-hub'
import { MAX_LIVE_SSE } from './constants'
import type { SessionMonitorItem } from './types'

interface FakeStream {
  input: ChatEventSubscription
  push: (ev: NexumEvent) => void
  end: () => void
  abortSeen: () => boolean
}

function pushableAdapter() {
  const streams: FakeStream[] = []
  const adapter = {
    subscribeEvents: (input: ChatEventSubscription): AsyncIterable<NexumEvent> => ({
      async *[Symbol.asyncIterator]() {
        const queue: NexumEvent[] = []
        let wake: (() => void) | null = null
        let finished = false
        let aborted = false
        const notify = () => { if (wake) { wake(); wake = null } }
        input.signal?.addEventListener('abort', () => {
          aborted = true
          finished = true
          notify()
        })
        streams.push({
          input,
          push: (ev) => { if (!finished) { queue.push(ev); notify() } },
          end: () => { finished = true; notify() },
          abortSeen: () => aborted,
        })
        while (true) {
          while (queue.length) {
            const next = queue.shift()
            if (next) yield next
          }
          if (finished || input.signal?.aborted) return
          await new Promise<void>((resolve) => { wake = resolve })
        }
      },
    }),
  } as unknown as ChatProtocolAdapter
  return { adapter, streams }
}

let seq = 0
function event(type: string, sessionID: string, data: Record<string, unknown> = {}): NexumEvent {
  seq += 1
  return {
    eventID: `ev-${seq}`, runID: `run-${seq}`, type: type as NexumEvent['type'], sessionID, sequence: seq,
    occurredAt: new Date().toISOString(), data: data as NexumEvent['data'],
  }
}

function runningItem(key: string, workspaceId: string): SessionMonitorItem {
  return {
    key, kind: 'WORKSPACE', projectId: 'p1', workspaceId, conversationSessionId: null,
    title: key, status: 'RUNNING', progressText: '运行中', pendingCount: 0,
    taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 0, stale: false,
  }
}

describe('session progress hub', () => {
  it('keeps the default background SSE budget within the browser connection budget', async () => {
    const { adapter, streams } = pushableAdapter()
    const hub = createSessionProgressHub({
      resolveConnection: () => ({ adapter, sessionId: 'rt-shared' }),
      onPatch: () => {},
    })
    const items = [runningItem('k1', 'ws1'), runningItem('k2', 'ws2'), runningItem('k3', 'ws3')]

    hub.syncSubscriptions(items)
    await vi.waitFor(() => expect(hub.activeBackgroundStreamCount()).toBe(MAX_LIVE_SSE))
    expect(streams.length).toBe(MAX_LIVE_SSE)
    hub.dispose()
  })

  it('maps tool, run settled and permission events to honest status/progress patches', () => {
    const toolPatch = mapProgressEventToPatch(event('tool.request', 's1', { toolName: 'bash' }))
    expect(toolPatch).toMatchObject({ status: 'RUNNING' })
    expect(toolPatch?.progressText).toContain('bash')
    expect(mapProgressEventToPatch(event('run.settled', 's1', { result: 'completed' }))?.status).toBe('COMPLETED')
    expect(mapProgressEventToPatch(event('run.settled', 's1', { result: 'failed' }))?.status).toBe('FAILED')
    expect(mapProgressEventToPatch(event('permission.requested', 's1'))?.status).toBe('WAITING_APPROVAL')
    expect(mapProgressEventToPatch(event('assistant.thinking', 's1'))).toBeNull()
  })

  it('allocates background streams within maxLiveSse budget and aborts excess when candidates shrink', async () => {
    const { adapter, streams } = pushableAdapter()
    const hub = createSessionProgressHub({
      resolveConnection: () => ({ adapter, sessionId: 'rt-shared' }),
      onPatch: () => {},
      maxLiveSse: 3,
    })
    const items = [runningItem('k1', 'ws1'), runningItem('k2', 'ws2'), runningItem('k3', 'ws3'), runningItem('k4', 'ws4')]

    hub.syncSubscriptions(items)
    await vi.waitFor(() => expect(hub.activeBackgroundStreamCount()).toBe(3))
    expect(streams.length).toBeLessThanOrEqual(3)

    hub.syncSubscriptions(items.slice(0, 1))
    await vi.waitFor(() => expect(hub.activeBackgroundStreamCount()).toBe(1))
    expect(streams.filter((stream) => stream.abortSeen()).length).toBeGreaterThanOrEqual(2)
    hub.dispose()
  })

  it('does not open duplicate streams while a connection resolver is pending', async () => {
    const { adapter, streams } = pushableAdapter()
    let resolveConnection: ((value: { adapter: ChatProtocolAdapter; sessionId: string }) => void) | undefined
    const connection = new Promise<{ adapter: ChatProtocolAdapter; sessionId: string }>((resolve) => {
      resolveConnection = resolve
    })
    const resolver = vi.fn(() => connection)
    const hub = createSessionProgressHub({
      resolveConnection: resolver,
      onPatch: () => {},
    })
    const item = runningItem('pending-key', 'ws-pending')

    hub.syncSubscriptions([item])
    hub.syncSubscriptions([item])
    hub.syncSubscriptions([item])
    expect(resolver).toHaveBeenCalledOnce()

    resolveConnection?.({ adapter, sessionId: 'rt-pending' })
    await vi.waitFor(() => expect(streams).toHaveLength(1))
    expect(hub.activeBackgroundStreamCount()).toBe(1)
    hub.dispose()
  })

  it('streams background events to patches and closes stream cleanly on run.settled terminal event', async () => {
    const { adapter, streams } = pushableAdapter()
    const patches: Array<{ key: string; patch: ProgressRowPatch }> = []
    const refresh = vi.fn()
    const hub = createSessionProgressHub({
      resolveConnection: () => ({ adapter, sessionId: 'rt-bg' }),
      onPatch: (key, patch) => { patches.push({ key, patch }) },
      requestSnapshotRefresh: refresh,
    })
    hub.syncSubscriptions([runningItem('k-bg', 'ws-bg')])
    await vi.waitFor(() => expect(streams).toHaveLength(1))

    streams[0]?.push(event('tool.request', 'rt-bg', { toolName: 'mvn' }))
    await vi.waitFor(() => expect(patches.length).toBe(1))
    expect(streams[0]?.input.sessionID).toBe('rt-bg')
    expect(patches[0]?.patch.progressText).toContain('mvn')

    streams[0]?.push(event('run.settled', 'rt-bg', { result: 'completed' }))
    await vi.waitFor(() => expect(hub.activeBackgroundStreamCount()).toBe(0))
    expect(patches.at(-1)?.patch.status).toBe('COMPLETED')
    expect(refresh).toHaveBeenCalled()
    hub.dispose()
    await flushPromises()
  })

  it('maps goal supervisor recovery signals to running instead of completed or failed', () => {
    expect(mapProgressEventToPatch(event('session.recovery.pending', 's1', {
      recovery: 'goal_supervisor', reason: 'verification_incomplete',
    }))?.status).toBe('RUNNING')
    expect(mapProgressEventToPatch(event('run.settled', 's1', { result: 'recovery_waiting' }))?.status).toBe('RUNNING')
    expect(mapProgressEventToPatch(event('run.failed', 's1', { recovery: 'goal_mode' }))?.status).toBe('RUNNING')
  })

  it('keeps background stream open across goal supervisor and goal_mode recovery sequences until final completion', async () => {
    const { adapter, streams } = pushableAdapter()
    const patches: ProgressRowPatch[] = []
    const hub = createSessionProgressHub({
      resolveConnection: () => ({ adapter, sessionId: 'rt-goal' }),
      onPatch: (_key, patch) => { patches.push(patch) },
      maxLiveSse: 1,
    })
    const item = runningItem('k-goal', 'ws-goal')
    hub.syncSubscriptions([item])
    await vi.waitFor(() => expect(streams).toHaveLength(1))

    const sharedRunID = 'run-goal-shared'
    const runEvent = (type: string, data: Record<string, unknown> = {}) => ({
      ...event(type, 'rt-goal', data), runID: sharedRunID,
    })

    streams[0]?.push(runEvent('run.started'))
    streams[0]?.push(runEvent('session.recovery.pending', { recovery: 'goal_supervisor', reason: 'verification_incomplete' }))
    streams[0]?.push(runEvent('run.settled', { result: 'recovery_waiting' }))
    streams[0]?.push(runEvent('run.started'))
    streams[0]?.push(runEvent('run.failed', { recovery: 'goal_mode', failureCode: 'NEXUM_MODEL_TIMEOUT' }))
    streams[0]?.push(runEvent('session.recovery.pending', { recovery: 'goal_mode' }))
    streams[0]?.push(runEvent('run.settled', { result: 'failed', failureCode: 'NEXUM_MODEL_TIMEOUT' }))
    streams[0]?.push(runEvent('run.started'))
    streams[0]?.push(runEvent('run.settled', { result: 'completed' }))

    await vi.waitFor(() => expect(hub.activeBackgroundStreamCount()).toBe(0))
    expect(patches.map((patch) => patch.status)).toEqual([
      'RUNNING', 'RUNNING', 'RUNNING',
      'RUNNING', 'RUNNING', 'RUNNING', 'RUNNING',
      'RUNNING', 'COMPLETED',
    ])
    hub.dispose()
    await flushPromises()
  })

  it('still treats unrecoverable goal_supervisor failure as a real terminal failure', async () => {
    const { adapter, streams } = pushableAdapter()
    const patches: ProgressRowPatch[] = []
    const hub = createSessionProgressHub({
      resolveConnection: () => ({ adapter, sessionId: 'rt-blocked' }),
      onPatch: (_key, patch) => { patches.push(patch) },
      maxLiveSse: 1,
    })
    hub.syncSubscriptions([runningItem('k-blocked', 'ws-blocked')])
    await vi.waitFor(() => expect(streams).toHaveLength(1))

    const sharedRunID = 'run-goal-blocked'
    const blockedData = { recovery: 'goal_supervisor', reason: 'unrecoverable_failure', failureCode: 'NEXUM_GOAL_BLOCKED' }
    streams[0]?.push({ ...event('run.failed', 'rt-blocked', blockedData), runID: sharedRunID })
    streams[0]?.push({ ...event('session.failed', 'rt-blocked', blockedData), runID: sharedRunID })
    streams[0]?.push({ ...event('run.settled', 'rt-blocked', { result: 'failed' }), runID: sharedRunID })

    await vi.waitFor(() => expect(hub.activeBackgroundStreamCount()).toBe(0))
    expect(patches.at(-1)?.status).toBe('FAILED')
    hub.dispose()
    await flushPromises()
  })
})


describe('progress hub onSessionEvent side-channel', () => {
  /**
   * 验证 onSessionEvent 旁路在后台 SSE 流推送事件时被调用，且 dispose 后停止转发。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('forwards ingest and tapped stream events to onSessionEvent and stops after dispose', async () => {
    const seen: string[] = []
    const { adapter, streams } = pushableAdapter()
    const item = runningItem('quick:sse-key', 'w1')
    const hub = createSessionProgressHub({
      resolveConnection: async () => ({ adapter, sessionId: 'sse-key' }),
      onPatch: () => {},
      onSessionEvent: (key, ev) => { seen.push(`${key}:${ev.type}`) },
      maxLiveSse: 2,
    })
    hub.syncSubscriptions([{ ...item, key: 'quick:sse-key', kind: 'QUICK' as const, workspaceId: null, conversationSessionId: 'sse-key' }])
    await flushPromises()
    expect(streams.length).toBe(1)
    streams[0]?.push(event('permission.requested', 'sse-key', { requestID: 'r-sse', action: 'shell', resource: 'pwd' }))
    await flushPromises()
    expect(seen).toContain('quick:sse-key:permission.requested')

    hub.dispose()
    const countAtDispose = seen.length
    hub.ingest('quick:sse-key', event('permission.requested', 'sse-key', { requestID: 'r-after' }))
    expect(seen.length).toBe(countAtDispose)
  })
})


describe('progress hub failure cooldown', () => {
  it('does not immediately reopen a failed stream during cooldown and retries after cooldown expires', async () => {
    vi.useFakeTimers()
    try {
      const adapter = {
        subscribeEvents: async function* () {
          throw new Error('stream disconnected')
        },
      } as unknown as ChatProtocolAdapter
      const resolver = vi.fn(() => ({ adapter, sessionId: 'rt-cool' }))
      const refresh = vi.fn()
      const hub = createSessionProgressHub({
        resolveConnection: resolver,
        onPatch: () => {},
        requestSnapshotRefresh: refresh,
      })
      const item = runningItem('quick:cool', 'ws-cool')
      hub.syncSubscriptions([item])
      await vi.advanceTimersByTimeAsync(0)
      await vi.advanceTimersByTimeAsync(0)

      expect(resolver).toHaveBeenCalledTimes(1)
      expect(refresh).toHaveBeenCalledTimes(1)
      expect(hub.activeBackgroundStreamCount()).toBe(0)

      hub.syncSubscriptions([item])
      await vi.advanceTimersByTimeAsync(10_000)
      expect(resolver).toHaveBeenCalledTimes(1)

      await vi.advanceTimersByTimeAsync(5_100)
      await vi.advanceTimersByTimeAsync(0)
      expect(resolver).toHaveBeenCalledTimes(2)
      hub.dispose()
    } finally {
      vi.useRealTimers()
    }
  })
})