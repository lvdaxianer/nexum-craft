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
})
