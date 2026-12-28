import { describe, expect, it, vi } from 'vitest'
import { ApiClient, ApiError, type ApiRequest } from './client'
import {
  getGlobalLoadingSnapshot,
  globalLoadingPendingCount,
  globalLoadingVisible,
} from '@/components/feedback/global-loading'

describe('ApiClient', () => {
  it('forwards method, path, body and query to the configured transport', async () => {
    const transport = { request: vi.fn().mockResolvedValue({ id: 'project-1' }) }
    const client = new ApiClient(transport)

    await expect(client.post('/projects', { name: '探索项目' }, { query: { page: 1 } })).resolves.toEqual({ id: 'project-1' })

    expect(transport.request).toHaveBeenCalledWith({
      method: 'POST',
      path: '/projects',
      body: { name: '探索项目' },
      query: { page: 1 },
    } satisfies ApiRequest)
  })

  it('preserves structured API errors for failure recovery', async () => {
    const transport = { request: vi.fn().mockRejectedValue(new ApiError(422, 'INVALID_PATH', '路径无效')) }
    const client = new ApiClient(transport)

    await expect(client.get('/settings')).rejects.toMatchObject({ status: 422, code: 'INVALID_PATH', message: '路径无效' })
  })

  it('forwards PATCH requests required by administrative status changes', async () => {
    const transport = { request: vi.fn().mockResolvedValue({ status: 'active' }) }
    const client = new ApiClient(transport)

    await expect(client.patch('/admin/users/42/status', { status: 'active' })).resolves.toEqual({ status: 'active' })

    expect(transport.request).toHaveBeenCalledWith({
      method: 'PATCH',
      path: '/admin/users/42/status',
      body: { status: 'active' },
    } satisfies ApiRequest)
  })

  it('refreshes once after a 401 response and retries with the new access token', async () => {
    const transport = {
      request: vi.fn()
        .mockRejectedValueOnce(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效'))
        .mockResolvedValueOnce({ id: 'project-1' }),
    }
    const refresh = vi.fn().mockResolvedValue('fresh-access-token')
    const client = new ApiClient(transport)
    client.setAccessToken('expired-access-token')
    client.setRefreshHandler(refresh)

    await expect(client.get('/projects')).resolves.toEqual({ id: 'project-1' })

    expect(refresh).toHaveBeenCalledOnce()
    expect(transport.request).toHaveBeenNthCalledWith(2, {
      method: 'GET',
      path: '/projects',
      headers: { Authorization: 'Bearer fresh-access-token' },
    } satisfies ApiRequest)
  })

  it('shares one refresh request across concurrent 401 responses', async () => {
    let resolveRefresh!: (token: string) => void
    const refreshPromise = new Promise<string>((resolve) => { resolveRefresh = resolve })
    const transport = {
      request: vi.fn()
        .mockRejectedValueOnce(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效'))
        .mockRejectedValueOnce(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效'))
        .mockResolvedValue({ ok: true }),
    }
    const refresh = vi.fn().mockReturnValue(refreshPromise)
    const client = new ApiClient(transport)
    client.setAccessToken('expired-access-token')
    client.setRefreshHandler(refresh)

    const first = client.get('/projects')
    const second = client.get('/dashboard/projects')
    await Promise.resolve()
    resolveRefresh('fresh-access-token')

    await expect(Promise.all([first, second])).resolves.toEqual([{ ok: true }, { ok: true }])
    expect(refresh).toHaveBeenCalledOnce()
    expect(transport.request).toHaveBeenCalledTimes(4)
  })

  it('exposes the shared refresh promise to authenticated protocol clients', async () => {
    let resolveRefresh!: (token: string) => void
    const refreshPromise = new Promise<string>((resolve) => { resolveRefresh = resolve })
    const refresh = vi.fn().mockReturnValue(refreshPromise)
    const client = new ApiClient({ request: vi.fn() })
    client.setRefreshHandler(refresh)

    const first = client.refreshForAuthenticatedRequest()
    const second = client.refreshForAuthenticatedRequest()
    resolveRefresh('fresh-access-token')

    await expect(Promise.all([first, second])).resolves.toEqual(['fresh-access-token', 'fresh-access-token'])
    expect(refresh).toHaveBeenCalledOnce()
    expect(client.getAccessToken()).toBe('fresh-access-token')
  })

  it('does not refresh requests explicitly marked as non-retryable', async () => {
    const transport = { request: vi.fn().mockRejectedValue(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效')) }
    const refresh = vi.fn().mockResolvedValue('fresh-access-token')
    const authenticationLost = vi.fn()
    const client = new ApiClient(transport)
    client.setRefreshHandler(refresh)
    client.setAuthenticationLostHandler(authenticationLost)

    await expect(client.post('/auth/refresh', undefined, { skipAuth: true, skipRefresh: true })).rejects.toMatchObject({ status: 401 })

    expect(refresh).not.toHaveBeenCalled()
    expect(authenticationLost).not.toHaveBeenCalled()
    expect(transport.request).toHaveBeenCalledOnce()
  })

  it('notifies when a protected request has no refresh path', async () => {
    const transport = { request: vi.fn().mockRejectedValue(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效')) }
    const authenticationLost = vi.fn()
    const client = new ApiClient(transport)
    client.setAuthenticationLostHandler(authenticationLost)

    await expect(client.get('/projects')).rejects.toMatchObject({ status: 401 })

    expect(authenticationLost).toHaveBeenCalledOnce()
  })

  it('notifies once when the refresh path cannot restore the session', async () => {
    const transport = { request: vi.fn().mockRejectedValue(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效')) }
    const authenticationLost = vi.fn()
    const client = new ApiClient(transport)
    client.setRefreshHandler(vi.fn().mockResolvedValue(null))
    client.setAuthenticationLostHandler(authenticationLost)

    await expect(client.get('/projects')).rejects.toMatchObject({ status: 401 })

    expect(authenticationLost).toHaveBeenCalledOnce()
  })

  it('notifies when a protected request remains unauthorized after refresh', async () => {
    const transport = {
      request: vi.fn()
        .mockRejectedValueOnce(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效'))
        .mockRejectedValueOnce(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效')),
    }
    const refresh = vi.fn().mockResolvedValue('fresh-access-token')
    const authenticationLost = vi.fn()
    const client = new ApiClient(transport)
    client.setAccessToken('expired-access-token')
    client.setRefreshHandler(refresh)
    client.setAuthenticationLostHandler(authenticationLost)

    await expect(client.get('/projects')).rejects.toMatchObject({ status: 401 })

    expect(refresh).toHaveBeenCalledOnce()
    expect(authenticationLost).toHaveBeenCalledOnce()
    expect(globalLoadingPendingCount.value).toBe(0)
  })

  it('tracks concurrent requests through the shared global loading state', async () => {
    vi.useFakeTimers()
    let resolveFirst!: (value: { ok: boolean }) => void
    let resolveSecond!: (value: { ok: boolean }) => void
    const firstResponse = new Promise<{ ok: boolean }>((resolve) => { resolveFirst = resolve })
    const secondResponse = new Promise<{ ok: boolean }>((resolve) => { resolveSecond = resolve })
    const transport = {
      request: vi.fn()
        .mockReturnValueOnce(firstResponse)
        .mockReturnValueOnce(secondResponse),
    }
    const client = new ApiClient(transport)

    try {
      const first = client.get('/first')
      const second = client.get('/second')

      expect(globalLoadingPendingCount.value).toBe(2)
      await vi.advanceTimersByTimeAsync(180)
      expect(globalLoadingVisible.value).toBe(true)
      resolveFirst({ ok: true })
      await first
      expect(globalLoadingPendingCount.value).toBe(1)
      expect(globalLoadingVisible.value).toBe(true)
      resolveSecond({ ok: true })
      await second
      expect(globalLoadingPendingCount.value).toBe(0)
      await vi.advanceTimersByTimeAsync(120)
      expect(globalLoadingVisible.value).toBe(false)
    } finally {
      vi.useRealTimers()
    }
  })

  it('records the HTTP method and path as the global loading source', async () => {
    let resolveRequest!: (value: { ok: boolean }) => void
    const response = new Promise<{ ok: boolean }>((resolve) => { resolveRequest = resolve })
    const client = new ApiClient({ request: vi.fn().mockReturnValue(response) })

    const request = client.get('/sessions')
    expect(getGlobalLoadingSnapshot().tasks).toEqual([
      expect.objectContaining({ source: 'GET /sessions' }),
    ])

    resolveRequest({ ok: true })
    await expect(request).resolves.toEqual({ ok: true })
    expect(globalLoadingPendingCount.value).toBe(0)
  })
})
