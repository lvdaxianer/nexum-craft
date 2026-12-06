import { afterEach, describe, expect, it, vi } from 'vitest'
import { createSessionNexumAdapter } from './api'

describe('session nexum adapter', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('subscribes through an absolute browser URL', async () => {
    const fetchMock = vi.fn().mockRejectedValue(new Error('aborted by test'))
    vi.stubGlobal('fetch', fetchMock)
    const controller = new AbortController()
    controller.abort()
    const adapter = createSessionNexumAdapter('workspace 1')

    const events = adapter.subscribeEvents({
      sessionID: 'session-1',
      afterSequence: 7,
      signal: controller.signal,
    })[Symbol.asyncIterator]()

    await expect(events.next()).rejects.toBeDefined()

    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(String(fetchMock.mock.calls[0]?.[0])).toBe(
      `${window.location.origin}/api/v1/workspaces/workspace%201/session/nexum/api/nexum/session/session-1/events?afterSequence=7`,
    )
  })
})
