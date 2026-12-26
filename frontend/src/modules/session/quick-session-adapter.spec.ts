import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { QuickSessionRecord } from './quick-session-api'
import { withQuickSessionAutoTitle } from './quick-session-adapter'
import { useSessionStore } from './stores/session.store'

function makeSession(titleSource: 'DEFAULT' | 'MANUAL' = 'DEFAULT'): QuickSessionRecord {
  return {
    id: 'quick-1', title: '新会话', titleSource, status: 'ACTIVE', workspaceId: 'ws-q1',
    forkedFromId: null, lastMessageAt: null, updatedAt: '2026-12-26T12:00:00Z', messageSummary: '', tags: [],
  }
}

describe('withQuickSessionAutoTitle', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('renames default-titled session from first sent text while preserving chat send', async () => {
    const store = useSessionStore()
    const current = makeSession('DEFAULT')
    const renameSpy = vi.spyOn(store, 'renameSession').mockResolvedValue({
      ...current, title: '排查慢 SQL', titleSource: 'AUTO',
    })
    const baseAdapter = {
      sendMessage: vi.fn().mockResolvedValue(undefined),
    } as unknown as ChatProtocolAdapter

    const wrapped = withQuickSessionAutoTitle(current.id, current, baseAdapter)
    await wrapped.sendMessage({ sessionID: current.id, text: '  排查慢 SQL 的连接超时  ' })

    expect(baseAdapter.sendMessage).toHaveBeenCalledTimes(1)
    expect(renameSpy).toHaveBeenCalledWith(current.id, '排查慢 SQL 的连接超时')
  })

  it('does not rename manually titled sessions and tolerates rename failure after sent message', async () => {
    const store = useSessionStore()
    const manual = makeSession('MANUAL')
    const manualSpy = vi.spyOn(store, 'renameSession').mockResolvedValue(manual)
    const baseAdapter = { sendMessage: vi.fn().mockResolvedValue(undefined) } as unknown as ChatProtocolAdapter
    await withQuickSessionAutoTitle(manual.id, manual, baseAdapter).sendMessage({ sessionID: manual.id, text: 'hello' })
    expect(manualSpy).not.toHaveBeenCalled()

    const def = makeSession('DEFAULT')
    const failSpy = vi.spyOn(store, 'renameSession').mockRejectedValue(new Error('rename fail'))
    vi.spyOn(store, 'getSessionById').mockReturnValue(def)
    await expect(withQuickSessionAutoTitle(def.id, def, baseAdapter).sendMessage({ sessionID: def.id, text: '新标题' }))
      .resolves.toBeUndefined()
    expect(failSpy).toHaveBeenCalled()
  })
})
