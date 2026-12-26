import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { listSessionMonitors } from './api'
import type { SessionMonitorPage } from './types'

vi.mock('@/api', () => ({
  apiClient: {
    get: vi.fn(),
  },
}))

describe('session monitor api', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('calls /session-monitors with explicit bounded query params and abort signal', async () => {
    const page: SessionMonitorPage = { items: [], page: 0, pageSize: 10, hasNext: false }
    vi.mocked(apiClient.get).mockResolvedValue(page)
    const controller = new AbortController()

    const result = await listSessionMonitors(0, 10, controller.signal)

    expect(result).toBe(page)
    expect(apiClient.get).toHaveBeenCalledWith('/session-monitors', {
      query: { page: 0, size: 10 },
      skipGlobalLoading: true,
      signal: controller.signal,
    })
  })

  it('clamps oversized size and negative page before hitting transport', async () => {
    vi.mocked(apiClient.get).mockResolvedValue({ items: [], page: 0, pageSize: 10, hasNext: false })
    await listSessionMonitors(-3, 99)
    expect(apiClient.get).toHaveBeenCalledWith('/session-monitors', {
      query: { page: 0, size: 10 },
      skipGlobalLoading: true,
    })
  })
})
