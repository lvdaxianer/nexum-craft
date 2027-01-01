import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as sessionApi from '../quick-session-api'
import { useSessionStore } from './session.store'
import { useMarketplaceStore } from '@/modules/marketplace/stores/marketplace.store'

const basePage = {
  page: 1,
  pageSize: 20,
  total: 2,
  totalPages: 1,
  hasNext: false,
}

const session = (id: string, title: string, personalSkillVersion?: number) => ({
  id,
  title,
  titleSource: 'DEFAULT' as const,
  status: 'ACTIVE' as const,
  workspaceId: `workspace-${id}`,
  forkedFromId: null,
  lastMessageAt: null,
  updatedAt: `2026-12-15T00:00:0${id}Z`,
  messageSummary: '',
  tags: [],
  personalSkillVersion,
})

describe('quick session store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('keeps stable row references when a page refresh only changes one session', async () => {
    vi.spyOn(sessionApi, 'listSessionsRequest').mockResolvedValue({
      ...basePage,
      items: [session('one', '一个会话'), session('two', '两个会话')],
    })
    const store = useSessionStore()
    await store.loadSessions({ page: 1 })
    const unchanged = store.listState.items.find((item) => item.id === 'one')

    vi.spyOn(sessionApi, 'listSessionsRequest').mockResolvedValue({
      ...basePage,
      items: [session('one', '一个会话'), session('two', '两个会话（已更新）')],
    })
    await store.loadSessions({ page: 1 })

    expect(store.listState.items.find((item) => item.id === 'one')).toBe(unchanged)
    expect(store.items.find((item) => item.id === 'two')?.title).toBe('两个会话（已更新）')
  })

  it('refreshes a row when only the personal Skill version changes', async () => {
    vi.spyOn(sessionApi, 'listSessionsRequest')
      .mockResolvedValueOnce({ ...basePage, items: [session('one', '一个会话', 1)] })
      .mockResolvedValueOnce({ ...basePage, items: [session('one', '一个会话', 2)] })
    const store = useSessionStore()

    await store.loadSessions({ page: 1 })
    const previous = store.getSessionById('one')
    await store.loadSessions({ page: 1 })

    expect(store.getSessionById('one')).not.toBe(previous)
    expect(store.getSessionById('one')?.personalSkillVersion).toBe(2)
  })

  it('ignores an older list response after the query changes', async () => {
    let resolveFirst!: (value: typeof basePage & { items: ReturnType<typeof session>[] }) => void
    const first = new Promise<typeof basePage & { items: ReturnType<typeof session>[] }>((resolve) => { resolveFirst = resolve })
    vi.spyOn(sessionApi, 'listSessionsRequest')
      .mockReturnValueOnce(first)
      .mockResolvedValueOnce({ ...basePage, items: [session('new', '新查询')] })
    const store = useSessionStore()

    const oldRequest = store.loadSessions({ query: '旧查询' })
    await store.loadSessions({ query: '新查询' })
    resolveFirst({ ...basePage, items: [session('old', '旧查询结果')] })
    await oldRequest

    expect(store.items.map((item) => item.id)).toEqual(['new'])
    expect(store.errorMessage).toBe('')
  })

  it('updates only sessions using a renamed tag', async () => {
    const tagged = { ...session('tagged', '带标签会话'), tags: [{ id: 'tag-1', name: '旧标签', color: '#111111' }] }
    const untouched = session('untouched', '无关会话')
    vi.spyOn(sessionApi, 'listSessionsRequest').mockResolvedValue({ ...basePage, items: [tagged, untouched] })
    vi.spyOn(sessionApi, 'updateSessionTagRequest').mockResolvedValue({ id: 'tag-1', name: '新标签', color: '#222222' })
    const store = useSessionStore()
    await store.loadSessions({ page: 1 })
    const untouchedReference = store.getSessionById('untouched')

    await store.updateTag('tag-1', { name: '新标签', color: '#222222' })

    expect(store.getSessionById('tagged')?.tags[0]).toMatchObject({ name: '新标签', color: '#222222' })
    expect(store.getSessionById('untouched')).toBe(untouchedReference)
  })

  it('removes a deleted archived session only after the API succeeds', async () => {
    const archived = { ...session('archived', '归档会话'), status: 'ARCHIVED' as const }
    const store = useSessionStore()
    store.$patch({ listState: { ...basePage, items: [archived], loading: false, error: '' } })
    const remove = vi.spyOn(sessionApi, 'deleteQuickSessionRequest').mockResolvedValue(undefined)

    await store.deleteSession('archived')

    expect(remove).toHaveBeenCalledWith('archived')
    expect(store.items).toEqual([])
    expect(store.listState.total).toBe(1)
    expect(store.pendingActions.archived).toBeUndefined()
  })

  it('keeps the archived session and clears pending state when deletion fails', async () => {
    const archived = { ...session('archived', '归档会话'), status: 'ARCHIVED' as const }
    const store = useSessionStore()
    store.$patch({ listState: { ...basePage, items: [archived], loading: false, error: '' } })
    vi.spyOn(sessionApi, 'deleteQuickSessionRequest').mockRejectedValue(new Error('磁盘清理失败，请重试'))

    await expect(store.deleteSession('archived')).rejects.toThrow('磁盘清理失败，请重试')

    expect(store.items).toEqual([archived])
    expect(store.pendingActions.archived).toBeUndefined()
  })

  it('uses one batch archive request and removes only confirmed successes', async () => {
    const first = session('first', '第一个')
    const second = session('second', '第二个')
    const store = useSessionStore()
    store.$patch({ listState: { ...basePage, items: [first, second], loading: false, error: '' } })
    const archive = vi.spyOn(sessionApi, 'batchArchiveQuickSessionsRequest').mockResolvedValue({
      action: 'ARCHIVE', requestedCount: 2, successIds: ['first'],
      failed: [{ id: 'second', errorCode: 'CONFLICT', message: '仅活动会话允许归档' }],
    })

    const result = await store.batchArchiveSessions(['first', 'second'])

    expect(archive).toHaveBeenCalledOnce()
    expect(archive).toHaveBeenCalledWith(['first', 'second'])
    expect(result.failed).toHaveLength(1)
    expect(store.items.map((item) => item.id)).toEqual(['second'])
    expect(store.listState.total).toBe(1)
    expect(store.pendingActions['batch:archive']).toBeUndefined()
  })

  it('uses one batch delete request and keeps Runtime failures retryable', async () => {
    const first = { ...session('first', '第一个'), status: 'ARCHIVED' as const }
    const second = { ...session('second', '第二个'), status: 'ARCHIVED' as const }
    const store = useSessionStore()
    store.$patch({ listState: { ...basePage, items: [first, second], loading: false, error: '' } })
    const remove = vi.spyOn(sessionApi, 'batchDeleteQuickSessionsRequest').mockResolvedValue({
      action: 'DELETE', requestedCount: 2, successIds: ['first'],
      failed: [{ id: 'second', errorCode: 'DELIVERY_NEXUM_UNAVAILABLE', message: 'Runtime 暂不可用' }],
    })

    const result = await store.batchDeleteSessions(['first', 'second'])

    expect(remove).toHaveBeenCalledOnce()
    expect(store.items.map((item) => item.id)).toEqual(['second'])
    expect(result.failed[0]?.id).toBe('second')
    expect(store.pendingActions['batch:delete']).toBeUndefined()
  })

  it('blocks a duplicate batch action while the first request is pending', async () => {
    const archived = { ...session('archived', '归档会话'), status: 'ARCHIVED' as const }
    const store = useSessionStore()
    store.$patch({ listState: { ...basePage, items: [archived], loading: false, error: '' } })
    let resolveRequest!: (result: Awaited<ReturnType<typeof sessionApi.batchDeleteQuickSessionsRequest>>) => void
    const remove = vi.spyOn(sessionApi, 'batchDeleteQuickSessionsRequest').mockReturnValue(new Promise((resolve) => {
      resolveRequest = resolve
    }))

    const first = store.batchDeleteSessions(['archived'])
    await vi.waitFor(() => expect(store.pendingActions['batch:delete']).toBe(true))
    await expect(store.batchDeleteSessions(['archived'])).rejects.toThrow()

    resolveRequest({ action: 'DELETE', requestedCount: 1, successIds: ['archived'], failed: [] })
    await first
    expect(remove).toHaveBeenCalledOnce()
  })

  it('deduplicates concurrent personal Skill synchronization and records the fingerprint', async () => {
    const sync = vi.spyOn(sessionApi, 'syncPersonalSkillsRequest').mockResolvedValue({
      sessionId: 'session-1',
      fingerprint: 'fingerprint-1',
      changed: false,
      skillVersion: 4,
    })
    const store = useSessionStore()

    const first = store.syncPersonalSkills('session-1')
    const second = store.syncPersonalSkills('session-1')

    await expect(first).resolves.toBe(true)
    await expect(second).resolves.toBe(true)
    await expect(store.syncPersonalSkills('session-1')).resolves.toBe(true)
    expect(sync).toHaveBeenCalledOnce()
    expect(store.personalSkillSyncStateFor('session-1')).toMatchObject({ status: 'success', fingerprint: 'fingerprint-1' })
  })

  it('synchronizes again after the user Skill version changes', async () => {
    const sync = vi.spyOn(sessionApi, 'syncPersonalSkillsRequest')
      .mockResolvedValueOnce({ sessionId: 'session-3', fingerprint: 'fingerprint-3a', changed: false, skillVersion: 4 })
      .mockResolvedValueOnce({ sessionId: 'session-3', fingerprint: 'fingerprint-3b', changed: true, skillVersion: 5 })
    const marketplaceStore = useMarketplaceStore()
    const store = useSessionStore()

    await expect(store.syncPersonalSkills('session-3')).resolves.toBe(true)
    marketplaceStore.advancePersonalSkillVersion()
    await expect(store.syncPersonalSkills('session-3')).resolves.toBe(true)

    expect(sync).toHaveBeenCalledTimes(2)
    expect(store.personalSkillSyncStateFor('session-3')).toMatchObject({ status: 'success', skillVersion: 5 })
  })

  it('keeps the Skill synchronization error retryable without a false success', async () => {
    vi.spyOn(sessionApi, 'syncPersonalSkillsRequest').mockRejectedValue(new Error('同步失败'))
    const store = useSessionStore()

    await expect(store.syncPersonalSkills('session-2')).resolves.toBe(false)

    expect(store.personalSkillSyncStateFor('session-2')).toMatchObject({ status: 'error', error: '同步失败' })
  })

  it('updates the active list row with the confirmed personal Skill version after sync', async () => {
    vi.spyOn(sessionApi, 'listSessionsRequest').mockResolvedValue({
      ...basePage,
      items: [session('session-1', '会话一', 1)],
    })
    vi.spyOn(sessionApi, 'syncPersonalSkillsRequest').mockResolvedValue({
      sessionId: 'session-1',
      fingerprint: 'fingerprint-2',
      changed: true,
      skillVersion: 2,
    })
    const store = useSessionStore()
    await store.loadSessions({ page: 1 })

    await expect(store.syncPersonalSkills('session-1')).resolves.toBe(true)

    expect(store.getSessionById('session-1')?.personalSkillVersion).toBe(2)
  })
})
