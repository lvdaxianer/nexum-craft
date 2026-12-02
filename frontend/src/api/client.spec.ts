import { describe, expect, it, vi } from 'vitest'
import { ApiClient, ApiError, type ApiRequest } from './client'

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

  it('does not refresh requests explicitly marked as non-retryable', async () => {
    const transport = { request: vi.fn().mockRejectedValue(new ApiError(401, 'ACCESS_TOKEN_INVALID', '登录状态已失效')) }
    const refresh = vi.fn().mockResolvedValue('fresh-access-token')
    const client = new ApiClient(transport)
    client.setRefreshHandler(refresh)

    await expect(client.post('/auth/refresh', undefined, { skipAuth: true, skipRefresh: true })).rejects.toMatchObject({ status: 401 })

    expect(refresh).not.toHaveBeenCalled()
    expect(transport.request).toHaveBeenCalledOnce()
  })
})
