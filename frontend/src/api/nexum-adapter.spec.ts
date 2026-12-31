import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { CHAT_HISTORY_PAGE_SIZE, createAuthenticatedChatAdapter, createAuthenticatedFetch } from './nexum-adapter'

describe('authenticated Nexum adapter', () => {
  afterEach(() => {
    apiClient.setAccessToken(null)
    apiClient.setRefreshHandler(null)
    apiClient.setAuthenticationLostHandler(null)
    vi.unstubAllGlobals()
  })

  it('refreshes an expired token and retries the Nexum request once', async () => {
    apiClient.setAccessToken('expired-access-token')
    apiClient.setRefreshHandler(vi.fn().mockResolvedValue('fresh-access-token'))
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(null, { status: 401 }))
      .mockResolvedValueOnce(new Response(null, { status: 200 }))

    const response = await createAuthenticatedFetch(fetchMock)('http://localhost:4096/api/nexum/session/session-1/prompt', {
      method: 'POST',
      body: JSON.stringify({ parts: [] }),
    })

    expect(response.status).toBe(200)
    expect(fetchMock).toHaveBeenCalledTimes(2)
    expect(new Headers(fetchMock.mock.calls[0]?.[1]?.headers).get('Authorization')).toBe('Bearer expired-access-token')
    expect(new Headers(fetchMock.mock.calls[1]?.[1]?.headers).get('Authorization')).toBe('Bearer fresh-access-token')
  })

  it('shares one refresh request across concurrent Nexum 401 responses', async () => {
    apiClient.setAccessToken('expired-access-token')
    let resolveRefresh!: (token: string) => void
    const refreshPromise = new Promise<string>((resolve) => { resolveRefresh = resolve })
    const refresh = vi.fn().mockReturnValue(refreshPromise)
    apiClient.setRefreshHandler(refresh)
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(null, { status: 401 }))
      .mockResolvedValueOnce(new Response(null, { status: 401 }))
      .mockResolvedValueOnce(new Response(null, { status: 200 }))
      .mockResolvedValueOnce(new Response(null, { status: 200 }))
    const authenticatedFetch = createAuthenticatedFetch(fetchMock)

    const first = authenticatedFetch('http://localhost:4096/api/nexum/first')
    const second = authenticatedFetch('http://localhost:4096/api/nexum/second')
    await Promise.resolve()
    resolveRefresh('fresh-access-token')

    await expect(Promise.all([first, second])).resolves.toHaveLength(2)
    expect(refresh).toHaveBeenCalledOnce()
    expect(fetchMock).toHaveBeenCalledTimes(4)
  })

  it('returns the original 401 when the refresh session is unavailable', async () => {
    apiClient.setAccessToken('expired-access-token')
    apiClient.setRefreshHandler(vi.fn().mockRejectedValue(new Error('refresh unavailable')))
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 401 }))

    const response = await createAuthenticatedFetch(fetchMock)('http://localhost:4096/api/nexum/session/session-1/state')

    expect(response.status).toBe(401)
    expect(fetchMock).toHaveBeenCalledOnce()
  })

  it('keeps the platform session when Runtime is temporarily unavailable', async () => {
    apiClient.setAccessToken('platform-access-token')
    const refresh = vi.fn().mockResolvedValue('fresh-access-token')
    const authenticationLost = vi.fn()
    apiClient.setRefreshHandler(refresh)
    apiClient.setAuthenticationLostHandler(authenticationLost)
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 503 }))

    const response = await createAuthenticatedFetch(fetchMock)(
      'http://localhost:4096/api/nexum/session/session-1/state',
    )

    expect(response.status).toBe(503)
    expect(refresh).not.toHaveBeenCalled()
    expect(authenticationLost).not.toHaveBeenCalled()
    expect(fetchMock).toHaveBeenCalledOnce()
  })

  it('keeps the platform session for a non-authentication bridge error', async () => {
    apiClient.setAccessToken('platform-access-token')
    const refresh = vi.fn().mockResolvedValue('fresh-access-token')
    const authenticationLost = vi.fn()
    apiClient.setRefreshHandler(refresh)
    apiClient.setAuthenticationLostHandler(authenticationLost)
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 403 }))

    const response = await createAuthenticatedFetch(fetchMock)(
      'http://localhost:4096/api/nexum/session/session-1/state',
    )

    expect(response.status).toBe(403)
    expect(refresh).not.toHaveBeenCalled()
    expect(authenticationLost).not.toHaveBeenCalled()
    expect(fetchMock).toHaveBeenCalledOnce()
  })

  it('does not retry again when the refreshed token is rejected', async () => {
    apiClient.setAccessToken('expired-access-token')
    apiClient.setRefreshHandler(vi.fn().mockResolvedValue('fresh-access-token'))
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(null, { status: 401 }))
      .mockResolvedValueOnce(new Response(null, { status: 401 }))

    const response = await createAuthenticatedFetch(fetchMock)('http://localhost:4096/api/nexum/session/session-1/events')

    expect(response.status).toBe(401)
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('notifies the app when the Nexum retry remains unauthorized', async () => {
    apiClient.setAccessToken('expired-access-token')
    apiClient.setRefreshHandler(vi.fn().mockResolvedValue('fresh-access-token'))
    const authenticationLost = vi.fn()
    apiClient.setAuthenticationLostHandler(authenticationLost)
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(new Response(null, { status: 401 }))
      .mockResolvedValueOnce(new Response(null, { status: 401 }))

    const response = await createAuthenticatedFetch(fetchMock)('http://localhost:4096/api/nexum/session/session-1/events')

    expect(response.status).toBe(401)
    expect(authenticationLost).toHaveBeenCalledOnce()
  })

  it('caps history page size at 15 while keeping cursors and smaller limits', async () => {
    apiClient.setAccessToken('platform-access-token')
    const fetchMock = vi.fn().mockImplementation(async () => new Response(JSON.stringify({
      data: { messages: [], hasMore: true, nextBefore: 42, lastSequence: 7 },
      meta: { protocolVersion: 'nexum.runtime.v1' },
    }), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    }))
    vi.stubGlobal('fetch', fetchMock)

    const adapter = createAuthenticatedChatAdapter('http://localhost:4096', fetchMock)
    expect(CHAT_HISTORY_PAGE_SIZE).toBe(15)

    await adapter.loadHistory({ sessionID: 'session-1' })
    const defaultUrl = new URL(String(fetchMock.mock.calls[0]?.[0]))
    expect(defaultUrl.searchParams.get('limit')).toBe('15')

    await adapter.loadHistory({ sessionID: 'session-1', limit: 100 })
    const cappedUrl = new URL(String(fetchMock.mock.calls[1]?.[0]))
    expect(cappedUrl.searchParams.get('limit')).toBe('15')

    const page = await adapter.loadHistory({ sessionID: 'session-1', limit: 5, before: 42 })
    const smallUrl = new URL(String(fetchMock.mock.calls[2]?.[0]))
    expect(smallUrl.searchParams.get('limit')).toBe('5')
    expect(smallUrl.searchParams.get('before')).toBe('42')
    expect(page.hasMore).toBe(true)
    expect(page.nextBefore).toBe(42)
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
