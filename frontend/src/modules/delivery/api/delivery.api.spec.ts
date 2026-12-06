import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { createDeliveryApi, createDeliveryNexumAdapter } from './delivery.api'

afterEach(() => {
  apiClient.setAccessToken(null)
  vi.unstubAllGlobals()
})

describe('delivery api contract', () => {
  it('uses the backend round and artifact endpoints', async () => {
    const client = {
      get: vi.fn().mockResolvedValue({}),
      post: vi.fn().mockResolvedValue({}),
    } as any
    const api = createDeliveryApi(client)

    await api.create('workspace-1', '需求', '正文')
    await api.snapshot('8')
    await api.latest('workspace-1')
    await api.generate('8', 'prd', '# PRD')
    await api.review('8', 'prd', 1, true, '通过')
    await api.runTests('8')
    await api.deploy('8')
    await api.bindNexumSession('8', 'session-1')

    expect(client.post).toHaveBeenNthCalledWith(
      1,
      '/workspaces/workspace-1/deliveries',
      { title: '需求', content: '正文' },
    )
    expect(client.post).toHaveBeenNthCalledWith(5, '/deliveries/8/deployment/run')
    expect(client.get).toHaveBeenNthCalledWith(1, '/deliveries/8')
    expect(client.get).toHaveBeenNthCalledWith(2, '/workspaces/workspace-1/deliveries/latest')
    expect(client.post).toHaveBeenNthCalledWith(6,
      '/deliveries/8/nexum-session',
      { sessionId: 'session-1' },
    )
  })

  it('subscribes through an absolute round bridge URL', async () => {
    const fetchMock = vi.fn().mockRejectedValue(new Error('aborted by test'))
    vi.stubGlobal('fetch', fetchMock)
    const controller = new AbortController()
    controller.abort()
    const adapter = createDeliveryNexumAdapter('8')

    const events = adapter.subscribeEvents({
      sessionID: 'session-1',
      signal: controller.signal,
    })[Symbol.asyncIterator]()

    await expect(events.next()).rejects.toBeDefined()

    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(String(fetchMock.mock.calls[0]?.[0])).toBe(
      `${window.location.origin}/api/v1/deliveries/8/nexum/api/nexum/session/session-1/events`,
    )
  })

  it('carries the platform access token for permission policy requests', async () => {
    apiClient.setAccessToken('delivery-access-token')
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ data: { rules: [] } }), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    }))
    vi.stubGlobal('fetch', fetchMock)

    const adapter = createDeliveryNexumAdapter('8')
    await adapter.loadPermissionMode?.('session-1')

    expect(new Headers(fetchMock.mock.calls[0]?.[1]?.headers).get('Authorization')).toBe('Bearer delivery-access-token')
  })
})
