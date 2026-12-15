import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { listSessionsRequest } from './quick-session-api'

describe('quick session API', () => {
  const requestSpy = vi.spyOn(mockApiTransport, 'request')

  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    requestSpy.mockClear()
  })

  it('sends explicit pagination and filters while normalizing backend page metadata', async () => {
    await expect(listSessionsRequest({ page: 2, pageSize: 20, query: '重构', tagId: 'tag-1' })).resolves.toMatchObject({
      page: 2,
      pageSize: 20,
    })

    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'GET',
      path: '/sessions',
      query: {
        q: '重构',
        tagId: 'tag-1',
        status: 'ACTIVE',
        page: 1,
        size: 20,
        sort: 'updatedAt',
        direction: 'desc',
      },
    }))
  })
})
