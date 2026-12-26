import { beforeEach, describe, expect, it, vi } from 'vitest'
import { beginGlobalLoading } from '@/components/feedback/global-loading'
import { ApiClient, type ApiRequest, type ApiTransport } from './client'

vi.mock('@/components/feedback/global-loading', () => ({
  beginGlobalLoading: vi.fn(() => vi.fn()),
}))

describe('ApiClient silent background loading option', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('skips global loading indicator only when skipGlobalLoading is true', async () => {
    const transport: ApiTransport = {
      async request<TResponse>(request: ApiRequest): Promise<TResponse> {
        return { path: request.path } as unknown as TResponse
      },
    }
    const client = new ApiClient(transport)

    await client.get('/background-poll', { skipGlobalLoading: true })
    expect(beginGlobalLoading).not.toHaveBeenCalled()

    await client.get('/normal-request')
    expect(beginGlobalLoading).toHaveBeenCalledTimes(1)
  })
})
