import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { createQuickSessionNexumAdapter, createSessionNexumAdapter } from './api'

describe('session nexum adapter', () => {
  afterEach(() => {
    apiClient.setAccessToken(null)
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

  it('routes quick sessions through the same-origin session proxy', async () => {
    const fetchMock = vi.fn().mockRejectedValue(new Error('aborted by test'))
    vi.stubGlobal('fetch', fetchMock)
    const controller = new AbortController()
    controller.abort()
    const adapter = createQuickSessionNexumAdapter('session 1')

    const events = adapter.subscribeEvents({ sessionID: 'session-1', signal: controller.signal })[Symbol.asyncIterator]()
    await expect(events.next()).rejects.toBeDefined()

    expect(String(fetchMock.mock.calls[0]?.[0])).toBe(
      `${window.location.origin}/api/v1/sessions/session%201/nexum/api/nexum/session/session-1/events`,
    )
  })

  it('carries the platform access token when loading permission mode', async () => {
    apiClient.setAccessToken('session-access-token')
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ data: { rules: [] } }), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    }))
    vi.stubGlobal('fetch', fetchMock)

    const adapter = createSessionNexumAdapter('workspace 1')
    await adapter.loadPermissionMode?.('session-1')

    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(new Headers(fetchMock.mock.calls[0]?.[1]?.headers).get('Authorization')).toBe('Bearer session-access-token')
  })

  it('carries the platform access token for every permission policy mutation', async () => {
    apiClient.setAccessToken('session-access-token')
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: { rules: [] } }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: { id: 'allow-all' } }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }))
    vi.stubGlobal('fetch', fetchMock)

    const adapter = createSessionNexumAdapter('workspace 1')
    await adapter.applyPermissionMode?.({ sessionID: 'session-1', mode: 'full' })

    expect(fetchMock).toHaveBeenCalledTimes(2)
    for (const [, init] of fetchMock.mock.calls) {
      expect(new Headers(init?.headers).get('Authorization')).toBe('Bearer session-access-token')
    }
  })
})
