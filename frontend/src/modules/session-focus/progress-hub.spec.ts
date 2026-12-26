import { flushPromises } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter, ChatEventSubscription, NexumEvent } from 'nexum-ai/chat-surface'
import { createSessionProgressHub, mapProgressEventToPatch, type ProgressRowPatch } from './progress-hub'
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
function event(type: NexumEvent['type'], sessionID: string, data: Record<string, unknown> = {}): NexumEvent {
  seq += 1
  return {
    eventID: `ev-${seq}`, runID: `run-${seq}`, type, sessionID, sequence: seq,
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
  it('maps tool, run settled and permission events to honest status/progress patches', () => {
    const toolPatch = mapProgressEventToPatch(event('tool.request', 's1', { toolName: 'bash' }))
    expect(toolPatch).toMatchObject({ status: 'RUNNING' })
    expect(toolPatch?.progressText).toContain('bash')
    expect(mapProgressEventToPatch(event('run.settled', 's1', { result: 'completed' }))?.status).toBe('COMPLETED')
    expect(mapProgressEventToPatch(event('run.settled', 's1', { result: 'failed' }))?.status).toBe('FAILED')
    expect(mapProgressEventToPatch(event('permission.requested', 's1'))?.status).toBe('WAITING_APPROVAL')
    expect(mapProgressEventToPatch(event('assistant.thinking', 's1'))).toBeNull()
  })

  it('wraps chat adapter with event tap sharing one stream with both chat consumer and card callback', async () => {
    const { adapter, streams } = pushableAdapter()
    const patches: Array<{ key: string; patch: ProgressRowPatch }> = []
    const hub = createSessionProgressHub({
      resolveConnection: () => undefined,
      onPatch: (key, patch) => { patches.push({ key, patch }) },
    })
    const tapped = hub.wrapAdapterWithTap('workspace:k1', adapter)

    const received: NexumEvent[] = []
    const consumer = (async () => {
      for await (const ev of tapped.subscribeEvents({ sessionID: 'rt-1' })) {
        received.push(ev)
        if (received.length >= 1) break
      }
    })()

    await vi.waitFor(() => expect(streams).toHaveLength(1))
    const pushed = event('tool.request', 'rt-1', { toolName: 'git' })
    streams[0]?.push(pushed)
    await consumer

    expect(streams).toHaveLength(1)
    expect(received).toEqual([pushed])
    expect(patches).toHaveLength(1)
    expect(patches[0]?.key).toBe('workspace:k1')
    expect(patches[0]?.patch.progressText).toContain('git')
    hub.dispose()
  })

  it('allocates background streams within SSE budget excluding resident hot chat keys and aborts excess on shrink', async () => {
    const { adapter, streams } = pushableAdapter()
    const hub = createSessionProgressHub({
      resolveConnection: () => ({ adapter, sessionId: 'rt-shared' }),
      onPatch: () => {},
      maxLiveSse: 4,
    })
    const items = [runningItem('k1', 'ws1'), runningItem('k2', 'ws2'), runningItem('k3', 'ws3'), runningItem('k4', 'ws4')]

    hub.syncSubscriptions(items, 2, new Set(['k1']))
    await vi.waitFor(() => expect(hub.activeBackgroundStreamCount()).toBe(2))
    expect(streams).toHaveLength(2)

    hub.syncSubscriptions(items, 4, new Set(['k1']))
    expect(hub.activeBackgroundStreamCount()).toBe(0)
    expect(streams.every((stream) => stream.abortSeen())).toBe(true)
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
    hub.syncSubscriptions([runningItem('k-bg', 'ws-bg')], 0, new Set())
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
    hub.syncSubscriptions([{ ...item, key: 'quick:sse-key', kind: 'QUICK' as const, workspaceId: null, conversationSessionId: 'sse-key' }], 0, new Set())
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
