import { afterEach, describe, expect, it, vi } from 'vitest'

describe('mock API response contract', () => {
  afterEach(() => {
    vi.doUnmock('@/mock/handlers/core.handlers')
    vi.resetModules()
  })

  it('unwraps a success envelope returned by a mock handler', async () => {
    vi.doMock('@/mock/handlers/core.handlers', () => ({
      createCoreHandlers: () => [{
        method: 'GET',
        pattern: /^\/contract$/,
        handler: () => ({ code: 'OK', message: '操作成功', data: { value: 1 } }),
      }],
      createMockDatabase: () => ({}),
    }))

    const { mockApiControl, mockApiTransport } = await import('./mock-api')
    mockApiControl.setDelay(0)

    await expect(mockApiTransport.request<{ value: number }>({ method: 'GET', path: '/contract' }))
      .resolves.toEqual({ value: 1 })
  })
})
