import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { createAuthenticatedChatAdapter } from './nexum-adapter'

describe('authenticated Nexum adapter', () => {
  afterEach(() => {
    apiClient.setAccessToken(null)
    vi.unstubAllGlobals()
  })

  it('adds the platform access token to permission policy requests', async () => {
    apiClient.setAccessToken('platform-access-token')
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ data: { rules: [] } }), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    }))
    vi.stubGlobal('fetch', fetchMock)

    const adapter = createAuthenticatedChatAdapter('http://localhost:4096', fetchMock)
    await adapter.loadPermissionMode?.('session-1')

    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(String(fetchMock.mock.calls[0]?.[0])).toBe(
      'http://localhost:4096/api/nexum/permission/policy?sessionID=session-1',
    )
    expect(new Headers(fetchMock.mock.calls[0]?.[1]?.headers).get('Authorization')).toBe('Bearer platform-access-token')
  })

  it('authenticates every policy request when changing the permission mode', async () => {
    apiClient.setAccessToken('platform-access-token')
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: { rules: [{ id: 'ask-rule', scope: 'global', resource: 'rm *', effect: 'ask' }] } }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: { id: 'allow-all' } }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }))
      .mockResolvedValueOnce(new Response(JSON.stringify({ data: { id: 'deleted' } }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }))
    vi.stubGlobal('fetch', fetchMock)

    const adapter = createAuthenticatedChatAdapter('http://localhost:4096', fetchMock)
    await adapter.applyPermissionMode?.({ sessionID: 'session-1', mode: 'full' })

    expect(fetchMock).toHaveBeenCalledTimes(3)
    for (const [, init] of fetchMock.mock.calls) {
      expect(new Headers(init?.headers).get('Authorization')).toBe('Bearer platform-access-token')
    }
  })
})
