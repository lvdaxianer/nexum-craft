import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import {
  archiveQuickSessionRequest,
  batchArchiveQuickSessionsRequest,
  batchDeleteQuickSessionsRequest,
  createQuickSessionRequest,
  deleteQuickSessionRequest,
  getQuickSessionRequest,
  forkQuickSessionRequest,
  listSessionsRequest,
  listSessionTagsRequest,
  restoreQuickSessionRequest,
  syncPersonalSkillsRequest,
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

    const page = await listSessionsRequest()
    expect(page.items[0]?.messageSummary).toBe('')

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
      skipGlobalLoading: true,
    }))
  })

  it('keeps session list, detail and tag recovery reads out of the fullscreen loader', async () => {
    const page = await listSessionsRequest()
    await expect(getQuickSessionRequest(page.items[0].id)).resolves.toMatchObject({ id: page.items[0].id })
    await expect(listSessionTagsRequest()).resolves.toBeInstanceOf(Array)

    expect(requestSpy).toHaveBeenNthCalledWith(1, expect.objectContaining({
      method: 'GET', path: '/sessions', skipGlobalLoading: true,
    }))
    expect(requestSpy).toHaveBeenNthCalledWith(2, expect.objectContaining({
      method: 'GET', path: `/sessions/${page.items[0].id}`, skipGlobalLoading: true,
    }))
    expect(requestSpy).toHaveBeenNthCalledWith(3, expect.objectContaining({
      method: 'GET', path: '/session-tags', skipGlobalLoading: true,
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

  it('gives Runtime-backed session creation a dedicated deadline', async () => {
    await createQuickSessionRequest()

    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'POST',
      path: '/sessions',
      timeoutMs: 60_000,
    }))
  })

  it('deletes an archived session through the real quick-session endpoint', async () => {
    await expect(deleteQuickSessionRequest('quick-session-2')).resolves.toBeUndefined()
    await expect(restoreQuickSessionRequest('quick-session-2')).rejects.toMatchObject({ code: 'SESSION_NOT_FOUND' })
  })

  it('sends one bounded request for batch session actions and normalizes item results', async () => {
    const post = vi.spyOn(apiClient, 'post')
      .mockResolvedValueOnce({
        action: 'ARCHIVE', requestedCount: 2, successIds: ['session-1'],
        failed: [{ id: 'session-2', errorCode: 'CONFLICT', message: '仅活动会话允许归档' }],
      })
      .mockResolvedValueOnce({ action: 'DELETE', requestedCount: 1, successIds: ['session-3'], failed: [] })

    await expect(batchArchiveQuickSessionsRequest(['session-1', 'session-1', 'session-2'])).resolves.toEqual({
      action: 'ARCHIVE', requestedCount: 2, successIds: ['session-1'],
      failed: [{ id: 'session-2', errorCode: 'CONFLICT', message: '仅活动会话允许归档' }],
    })
    await expect(batchDeleteQuickSessionsRequest(['session-3'])).resolves.toMatchObject({ action: 'DELETE', successIds: ['session-3'] })

    expect(post).toHaveBeenNthCalledWith(1, '/sessions/batch/archive', { sessionIds: ['session-1', 'session-2'] })
    expect(post).toHaveBeenNthCalledWith(2, '/sessions/batch/delete', { sessionIds: ['session-3'] })
  })

  it('normalizes the session id returned by the personal Skill sync endpoint', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue({ sessionId: 42, fingerprint: 'fp-42', changed: true, skillVersion: 3 })

    await expect(syncPersonalSkillsRequest('session/42')).resolves.toEqual({
      sessionId: '42',
      fingerprint: 'fp-42',
      changed: true,
      skillVersion: 3,
    })
    expect(post).toHaveBeenCalledWith('/sessions/session%2F42/personal-skills/sync')
  })
})
