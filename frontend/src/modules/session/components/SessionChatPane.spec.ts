import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { QuickSessionRecord } from '../quick-session-api'
import { useSessionStore } from '../stores/session.store'
import SessionChatPane from './SessionChatPane.vue'

const adapterSend = vi.fn().mockResolvedValue(undefined)
const adapter = { sendMessage: adapterSend } as unknown as ChatProtocolAdapter

vi.mock('../api', () => ({
  createQuickSessionNexumAdapter: vi.fn(() => adapter),
  getQuickSessionRequest: vi.fn(),
}))

const session = (overrides: Partial<QuickSessionRecord> = {}): QuickSessionRecord => ({
  id: 'session-1',
  title: '新会话',
  titleSource: 'DEFAULT',
  status: 'ACTIVE',
  workspaceId: 'workspace-1',
  forkedFromId: null,
  lastMessageAt: null,
  updatedAt: '2026-12-15T10:00:00Z',
  messageSummary: '',
  tags: [],
  ...overrides,
})

function mountChat(current: QuickSessionRecord, readOnly = false) {
  const pinia = createPinia()
  const store = useSessionStore(pinia)
  store.$patch({
    listState: { items: [current], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' },
  })
  return { store, wrapper: mount(SessionChatPane, {
    props: { sessionId: current.id, readOnly },
    global: {
      plugins: [pinia],
      stubs: {
        AgentChatSurface: {
          props: ['adapter'],
          template: '<button data-testid="send-message" @click="adapter.sendMessage({ sessionID: \'session-1\', text: \'整理接口\' })">发送</button>',
        },
      },
    },
  }) }
}

describe('SessionChatPane', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('auto-renames a default session after the first message', async () => {
    const { store, wrapper } = mountChat(session())
    const rename = vi.spyOn(store, 'renameSession').mockResolvedValue(session({ title: '整理接口', titleSource: 'AUTO' }))
    await flushPromises()

    await wrapper.get('[data-testid="send-message"]').trigger('click')
    await flushPromises()

    expect(adapterSend).toHaveBeenCalledWith({ sessionID: 'session-1', text: '整理接口' })
    expect(rename).toHaveBeenCalledWith('session-1', '整理接口')
  })

  it('shows an archived session as read-only without mounting chat input', async () => {
    const { wrapper } = mountChat(session({ status: 'ARCHIVED' }), true)
    await flushPromises()

    expect(wrapper.get('[data-testid="session-readonly"]').text()).toContain('会话已归档')
    expect(wrapper.find('[data-testid="send-message"]').exists()).toBe(false)
  })

  it('does not overwrite a title that was manually changed before sending', async () => {
    const { store, wrapper } = mountChat(session())
    const rename = vi.spyOn(store, 'renameSession').mockResolvedValue(session({ title: '人工标题', titleSource: 'MANUAL' }))
    await flushPromises()
    store.$patch({
      listState: { items: [session({ title: '人工标题', titleSource: 'MANUAL' })], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' },
    })

    await wrapper.get('[data-testid="send-message"]').trigger('click')
    await flushPromises()

    expect(rename).not.toHaveBeenCalled()
  })
})
