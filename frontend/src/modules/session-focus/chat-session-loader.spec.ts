import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import {
  createQuickSessionNexumAdapter,
  createSessionNexumAdapter,
  getSessionBindingRequest,
  syncWorkspacePersonalSkillsRequest,
} from '@/modules/session/api'
import { getQuickSessionRequest, type QuickSessionRecord } from '@/modules/session/quick-session-api'
import { useSessionStore } from '@/modules/session/stores/session.store'
import { loadSessionChatTarget } from './chat-session-loader'

vi.mock('@/modules/session/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/modules/session/api')>()
  return {
    ...actual,
    getSessionBindingRequest: vi.fn(),
    syncWorkspacePersonalSkillsRequest: vi.fn(),
    createSessionNexumAdapter: vi.fn(),
    createQuickSessionNexumAdapter: vi.fn(),
  }
})

vi.mock('@/modules/session/quick-session-api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/modules/session/quick-session-api')>()
  return { ...actual, getQuickSessionRequest: vi.fn() }
})

function fakeAdapter(): ChatProtocolAdapter {
  return {
    sendMessage: vi.fn().mockResolvedValue(undefined),
    subscribeEvents: () => ({ async *[Symbol.asyncIterator]() {} }),
  } as unknown as ChatProtocolAdapter
}

function quickRecord(overrides: Partial<QuickSessionRecord> = {}): QuickSessionRecord {
  return {
    id: 'q-100', title: '慢 SQL 排查', titleSource: 'MANUAL', status: 'ACTIVE', workspaceId: 'tmp-ws-100',
    forkedFromId: null, lastMessageAt: null, updatedAt: '2026-12-26T12:00:00Z', messageSummary: '', tags: [], ...overrides,
  }
}

describe('loadSessionChatTarget', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
    window.localStorage.clear()
    vi.mocked(createSessionNexumAdapter).mockReturnValue(fakeAdapter())
    vi.mocked(createQuickSessionNexumAdapter).mockReturnValue(fakeAdapter())
    vi.mocked(syncWorkspacePersonalSkillsRequest).mockResolvedValue({ workspaceId: 'w-1', fingerprint: 'fp', changed: false })
  })

  it('workspace target syncs personal skills before creating adapter and uses binding runtime sessionId', async () => {
    vi.mocked(getSessionBindingRequest).mockResolvedValue({
      projectId: 'p-1', workspaceId: 'w-1', scenario: 'qa', sessionId: 'rt-session-999',
      textModelId: 'm1', multimodalModelId: 'm2', modelSnapshot: '{}', lastEventSequence: 1,
      status: 'ACTIVE', sessionRoute: '/workspaces/w-1/session', repositories: [],
    })

    const resolved = await loadSessionChatTarget({ kind: 'WORKSPACE', workspaceId: 'w-1' }, { fallbackTitle: '仓库权限工作区' })

    expect(syncWorkspacePersonalSkillsRequest).toHaveBeenCalledWith('w-1')
    expect(createSessionNexumAdapter).toHaveBeenCalledWith('w-1')
    expect(resolved.chatSessionId).toBe('rt-session-999')
    expect(resolved.title).toBe('仓库权限工作区')
    expect(resolved.readOnly).toBe(false)
    expect(resolved.adapter).not.toBeNull()
    expect(resolved.workbenchPath).toBe('/workspaces/w-1/session')
  })

  it('workspace skill sync failure rejects and never creates chat adapter', async () => {
    vi.mocked(getSessionBindingRequest).mockResolvedValue({
      projectId: 'p-1', workspaceId: 'w-1', scenario: 'qa', sessionId: 'rt-session-999',
      textModelId: 'm1', multimodalModelId: 'm2', modelSnapshot: '{}', lastEventSequence: 1,
      status: 'ACTIVE', sessionRoute: '/workspaces/w-1/session', repositories: [],
    })
    vi.mocked(syncWorkspacePersonalSkillsRequest).mockRejectedValue(new Error('skill sync down'))

    await expect(loadSessionChatTarget({ kind: 'WORKSPACE', workspaceId: 'w-1' })).rejects.toThrow('skill sync down')
    expect(createSessionNexumAdapter).not.toHaveBeenCalled()
  })

  it('archived workspace returns read-only resolution without syncing skills', async () => {
    vi.mocked(getSessionBindingRequest).mockResolvedValue({
      projectId: 'p-1', workspaceId: 'w-1', scenario: 'qa', sessionId: 'rt-archived',
      textModelId: 'm1', multimodalModelId: 'm2', modelSnapshot: '{}', lastEventSequence: 1,
      status: 'ARCHIVED', sessionRoute: '/workspaces/w-1/session', repositories: [],
    })
    const resolved = await loadSessionChatTarget({ kind: 'WORKSPACE', workspaceId: 'w-1' })
    expect(resolved.readOnly).toBe(true)
    expect(resolved.adapter).toBeNull()
    expect(syncWorkspacePersonalSkillsRequest).not.toHaveBeenCalled()
  })

  it('quick target uses platform session.id as chat session id and syncs personal skills with true result check', async () => {
    vi.mocked(getQuickSessionRequest).mockResolvedValue(quickRecord())
    const store = useSessionStore()
    const syncSpy = vi.spyOn(store, 'syncPersonalSkills').mockResolvedValue(true)
    const wrapAdapter = vi.fn((adapter: ChatProtocolAdapter) => adapter)

    const resolved = await loadSessionChatTarget(
      { kind: 'QUICK', conversationSessionId: 'q-100' },
      { wrapAdapter },
    )

    expect(syncSpy).toHaveBeenCalledWith('q-100')
    expect(createQuickSessionNexumAdapter).toHaveBeenCalledWith('q-100')
    expect(wrapAdapter).toHaveBeenCalledTimes(1)
    expect(resolved.chatSessionId).toBe('q-100')
    expect(resolved.title).toBe('慢 SQL 排查')
    expect(resolved.readOnly).toBe(false)
  })

  it('quick skill sync returning false rejects without creating adapter; archived quick returns readOnly', async () => {
    vi.mocked(getQuickSessionRequest).mockResolvedValue(quickRecord())
    const store = useSessionStore()
    vi.spyOn(store, 'syncPersonalSkills').mockResolvedValue(false)

    await expect(loadSessionChatTarget({ kind: 'QUICK', conversationSessionId: 'q-100' })).rejects.toThrow()
    expect(createQuickSessionNexumAdapter).not.toHaveBeenCalled()

    vi.mocked(getQuickSessionRequest).mockResolvedValue(quickRecord({ status: 'ARCHIVED' }))
    const archived = await loadSessionChatTarget({ kind: 'QUICK', conversationSessionId: 'q-100' })
    expect(archived.readOnly).toBe(true)
    expect(archived.adapter).toBeNull()
    expect(archived.actionPath).toContain('/sessions/archive')
  })
})
