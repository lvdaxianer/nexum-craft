import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter, NexumEvent } from 'nexum-ai/chat-surface'
import { withChatCompletionNotification } from './chat-completion-notify'

class MockNotification {
  static permission: NotificationPermission = 'granted'
  static requestPermission = vi.fn(async () => 'granted')
  static instances: MockNotification[] = []

  constructor(public title: string, public options?: NotificationOptions) {
    MockNotification.instances.push(this)
  }
}

function makeEvent(type: NexumEvent['type'], runID: string, data?: Record<string, unknown>): NexumEvent {
  return {
    eventID: `${runID}-${type}-${Math.random()}`,
    runID,
    sessionID: 'session-1',
    type,
    sequence: 1,
    occurredAt: '2026-12-25T00:00:00.000Z',
    data: data as NexumEvent['data'],
  } as NexumEvent
}

function makeAdapter(batches: NexumEvent[][]): ChatProtocolAdapter {
  const sendMessage = vi.fn(async () => {})
  return {
    subscribeEvents: vi.fn(async function* () {
      for (const batch of batches) {
        for (const event of batch) yield event
      }
    }),
    sendMessage,
  } as unknown as ChatProtocolAdapter
}

beforeEach(() => {
  MockNotification.instances = []
  Object.defineProperty(window, 'Notification', { configurable: true, value: MockNotification })
  window.localStorage.setItem('nexum.systemNotifyEnabled', 'true')
  vi.spyOn(document, 'hasFocus').mockReturnValue(false)
})

describe('withChatCompletionNotification', () => {
  it('forwards every event unchanged and notifies once per run despite multiple terminal events', async () => {
    const events = [
      makeEvent('run.started', 'run-a'),
      makeEvent('assistant.text', 'run-a', { content: '处理中' }),
      makeEvent('run.settled', 'run-a', { result: 'completed' }),
      makeEvent('session.completed', 'run-a'),
    ]
    const wrapped = withChatCompletionNotification(makeAdapter([events]), { title: () => '我的开发会话' })

    const received: NexumEvent[] = []
    for await (const event of wrapped.subscribeEvents({ sessionID: 'session-1' })) received.push(event)

    expect(received).toEqual(events)
    expect(MockNotification.instances).toHaveLength(1)
    expect(MockNotification.instances[0].title).toBe('我的开发会话')
    expect(MockNotification.instances[0].options?.tag).toContain('run-a')
  })

  it('deduplicates notifications across concurrent subscribers of the same run', async () => {
    const runId = 'run-concurrent-shared'
    const events = [makeEvent('run.started', runId), makeEvent('run.settled', runId, { result: 'completed' })]
    const source = makeAdapter([events])
    const wrapped = withChatCompletionNotification(source, { title: '并发订阅' })

    await Promise.all([
      (async () => { for await (const _e of wrapped.subscribeEvents({ sessionID: 'session-1' })) void _e })(),
      (async () => { for await (const _e of wrapped.subscribeEvents({ sessionID: 'session-1' })) void _e })(),
    ])

    expect(MockNotification.instances).toHaveLength(1)
  })

  it('ignores replayed terminal events without active run start', async () => {
    const wrapped = withChatCompletionNotification(
      makeAdapter([[makeEvent('run.settled', 'run-replay-old', { result: 'completed' })]]),
      { title: '旧会话' },
    )
    for await (const _e of wrapped.subscribeEvents({ sessionID: 'session-1' })) void _e

    expect(MockNotification.instances).toHaveLength(0)
  })

  it('notifies failed and timeout runs but stays silent for cancelled runs', async () => {
    const wrapped = withChatCompletionNotification(
      makeAdapter([[
        makeEvent('run.started', 'run-ok-cancel'),
        makeEvent('run.settled', 'run-ok-cancel', { result: 'cancelled' }),
        makeEvent('run.started', 'run-failed-x'),
        makeEvent('run.settled', 'run-failed-x', { result: 'failed' }),
        makeEvent('run.started', 'run-timeout-x'),
        makeEvent('run.settled', 'run-timeout-x', { result: 'timeout' }),
      ]]),
      { title: '状态区分' },
    )
    for await (const _e of wrapped.subscribeEvents({ sessionID: 'session-1' })) void _e

    expect(MockNotification.instances).toHaveLength(2)
  })

  it('respects enabled option and preserves non-wrapped adapter methods', async () => {
    const source = makeAdapter([[makeEvent('run.started', 'run-disabled'), makeEvent('run.settled', 'run-disabled', { result: 'completed' })]])
    const wrapped = withChatCompletionNotification(source, { title: '关闭中', enabled: () => false })

    expect(wrapped.sendMessage).toBe(source.sendMessage)
    for await (const _e of wrapped.subscribeEvents({ sessionID: 'session-1' })) void _e
    expect(MockNotification.instances).toHaveLength(0)
  })
})
