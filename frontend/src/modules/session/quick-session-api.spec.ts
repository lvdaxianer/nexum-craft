import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import {
  archiveQuickSessionRequest,
  createQuickSessionRequest,
  deleteQuickSessionRequest,
  forkQuickSessionRequest,
  listSessionsRequest,
  restoreQuickSessionRequest,
} from './quick-session-api'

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

  it('supports the create, archive, restore and fork lifecycle in the mock contract', async () => {
    const created = await createQuickSessionRequest()
    expect(created.title).toBe('新会话')
    expect(created.status).toBe('ACTIVE')

    const archived = await archiveQuickSessionRequest(created.id)
    expect(archived.status).toBe('ARCHIVED')
    const restored = await restoreQuickSessionRequest(created.id)
    expect(restored.status).toBe('ACTIVE')

    const forked = await forkQuickSessionRequest(created.id, 'fork-idempotency-key')
    expect(forked.id).not.toBe(created.id)
    expect(forked.forkedFromId).toBe(created.id)
    expect(forked.status).toBe('ACTIVE')
  })

  it('deletes an archived session through the real quick-session endpoint', async () => {
    await expect(deleteQuickSessionRequest('quick-session-2')).resolves.toBeUndefined()
    await expect(restoreQuickSessionRequest('quick-session-2')).rejects.toMatchObject({ code: 'SESSION_NOT_FOUND' })
  })
})
