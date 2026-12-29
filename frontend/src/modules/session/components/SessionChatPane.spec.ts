import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { QuickSessionRecord } from '../quick-session-api'
import { useSessionStore } from '../stores/session.store'
import SessionChatPane from './SessionChatPane.vue'
import { sessionRuntime } from '../session-runtime/session-runtime'
import { getQuickSessionRequest } from '../quick-session-api'
import * as sessionApi from '../api'

const adapterSend = vi.fn().mockResolvedValue(undefined)
const adapter = { sendMessage: adapterSend } as unknown as ChatProtocolAdapter

vi.mock('../api', () => ({
  createQuickSessionNexumAdapter: vi.fn(() => adapter),
  getQuickSessionRequest: vi.fn(),
}))

vi.mock('../quick-session-api', async () => {
  const actual = await vi.importActual<typeof import('../quick-session-api')>('../quick-session-api')
  return { ...actual, getQuickSessionRequest: vi.fn() }
})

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

function mountChat(current: QuickSessionRecord, readOnly = false, composerDisabledHint?: string, reloadToken = 0) {
  const pinia = createPinia()
  const store = useSessionStore(pinia)
  store.$patch({
    listState: { items: [current], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' },
  })
  return { store, wrapper: mount(SessionChatPane, {
    props: { sessionId: current.id, readOnly, composerDisabledHint, reloadToken },
    global: {
      plugins: [pinia],
      stubs: {
        AgentChatSurface: {
          props: ['adapter', 'composerDisabledHint'],
          template: '<div data-testid="agent-chat-surface" :data-disabled-hint="composerDisabledHint"><button data-testid="send-message" @click="adapter.sendMessage({ sessionID: \'session-1\', text: \'整理接口\' })">发送</button></div>',
        },
      },
    },
  }) }
}

describe('SessionChatPane', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  afterEach(() => {
    sessionRuntime.deactivate()
  })

  it('auto-renames a default session after the first message', async () => {
    const { store, wrapper } = mountChat(session())
    const rename = vi.spyOn(store, 'renameSession').mockResolvedValue(session({ title: '整理接口', titleSource: 'AUTO' }))
    await flushPromises()

    await sessionRuntime.activeTarget.value?.adapter.sendMessage({ sessionID: 'session-1', text: '整理接口' } as never)
    await flushPromises()

    expect(adapterSend).toHaveBeenCalledWith({ sessionID: 'session-1', text: '整理接口' })
    expect(rename).toHaveBeenCalledWith('session-1', '整理接口')
  })

  it('renders the notice slot between the chat header and message body', async () => {
    const wrapper = mount(SessionChatPane, {
      props: { sessionId: session().id, readOnly: false, reloadToken: 0 },
      global: { plugins: [createPinia()], stubs: { AgentChatSurface: true } },
      slots: {
        notice: '<div data-testid="chat-notice">同步提示</div>',
        actions: '<button type="button" data-testid="chat-header-action">共享地址</button>',
      },
    })
    await flushPromises()

    const header = wrapper.get('.session-chat-pane__header').element
    const notice = wrapper.get('[data-testid="chat-notice"]').element
    expect(header.nextElementSibling).toBe(notice)
    expect(notice.nextElementSibling?.classList.contains('session-chat-pane__body')).toBe(true)
    expect(wrapper.find('.session-chat-pane__header [data-testid="chat-header-action"]').exists()).toBe(true)
  })

  it('shows an archived session as read-only without mounting chat input', async () => {
    const { wrapper } = mountChat(session({ status: 'ARCHIVED' }), true)
    await flushPromises()

    expect(wrapper.get('[data-testid="session-readonly"]').text()).toContain('会话已归档')
    expect(wrapper.find('[data-testid="send-message"]').exists()).toBe(false)
  })

  it('keeps the session pane mounted and forwards the sync lock to the composer', async () => {
    const { wrapper } = mountChat(session(), false, '个人 Skill 正在同步')
    await flushPromises()

    expect(wrapper.find('[data-testid="session-chat-pane"]').exists()).toBe(true)
    expect(sessionRuntime.activeTarget.value?.composerDisabledHint).toBe('个人 Skill 正在同步')
  })

  it('registers the loaded quick session with the shared runtime slot', async () => {
    mountChat(session())
    await flushPromises()

    expect(sessionRuntime.activeTarget.value).toMatchObject({
      key: 'quick:session-1',
      sessionId: 'session-1',
      slotSelector: '#session-runtime-slot',
    })
  })

  it('reloads the active session when the parent increments the reload token', async () => {
    const { wrapper } = mountChat(session())
    await flushPromises()
    vi.mocked(sessionApi.createQuickSessionNexumAdapter).mockClear()

    await wrapper.setProps({ reloadToken: 1 })
    await flushPromises()

    expect(sessionApi.createQuickSessionNexumAdapter).toHaveBeenCalledOnce()
    expect(sessionRuntime.activeTarget.value?.sessionId).toBe('session-1')
  })

  it('turns an unresolved session request into a retryable error', async () => {
    vi.useFakeTimers()
    vi.mocked(getQuickSessionRequest).mockImplementation(() => new Promise(() => undefined))
    const pinia = createPinia()
    const wrapper = mount(SessionChatPane, {
      props: { sessionId: 'missing-session', readOnly: false, reloadToken: 0 },
      global: { plugins: [pinia] },
    })

    await vi.advanceTimersByTimeAsync(15_001)

    expect(wrapper.get('[data-testid="session-chat-retry"]').text()).toContain('重试')
    expect(wrapper.get('[data-testid="session-chat-error"]').text()).toContain('会话加载失败')
    vi.useRealTimers()
  })

  it('keeps the active runtime target when the route pane is unmounted', async () => {
    const { wrapper } = mountChat(session())
    await flushPromises()

    expect(sessionRuntime.activeTarget.value?.key).toBe('quick:session-1')
    wrapper.unmount()

    expect(sessionRuntime.activeTarget.value?.key).toBe('quick:session-1')
  })

  it('keeps the previous foreground target until the next session is ready', async () => {
    const first = session()
    const second = session({ id: 'session-2', title: '第二个会话' })
    let resolveSecond!: (value: QuickSessionRecord) => void
    const deferred = new Promise<QuickSessionRecord>((resolve) => { resolveSecond = resolve })
    vi.mocked(getQuickSessionRequest).mockImplementationOnce(() => deferred)
    const { wrapper } = mountChat(first)
    await flushPromises()
    expect(sessionRuntime.activeTarget.value?.sessionId).toBe('session-1')

    await wrapper.setProps({ sessionId: second.id })
    await Promise.resolve()

    expect(sessionRuntime.activeTarget.value?.sessionId).toBe('session-1')

    // The next target is activated only after its session data is available.
    resolveSecond(second)
    await flushPromises()
    expect(sessionRuntime.activeTarget.value?.sessionId).toBe('session-2')
  })

  it('keeps the runtime slot and old target through a failed switch, then recovers on retry', async () => {
    const first = session()
    const second = session({ id: 'session-2', title: '第二个会话' })
    vi.mocked(getQuickSessionRequest)
      .mockRejectedValueOnce(new Error('网络不可用'))
      .mockResolvedValueOnce(second)
    const { wrapper } = mountChat(first)
    await flushPromises()

    await wrapper.setProps({ sessionId: second.id })
    await flushPromises()

    expect(wrapper.find('[data-testid="session-runtime-slot"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="session-chat-error"]').exists()).toBe(true)
    expect(sessionRuntime.activeTarget.value?.sessionId).toBe(first.id)

    await wrapper.get('[data-testid="session-chat-retry"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="session-chat-error"]').exists()).toBe(false)
    expect(sessionRuntime.activeTarget.value?.sessionId).toBe(second.id)
  })

  it('delays the loading overlay for slow metadata and skips it for cached targets', async () => {
    vi.useFakeTimers()
    try {
      const first = session()
      const cachedSecond = session({ id: 'session-cached', title: '缓存会话' })
      const slowThird = session({ id: 'session-slow', title: '慢速会话' })
      let resolveSlow!: (value: QuickSessionRecord) => void
      const slowRequest = new Promise<QuickSessionRecord>((resolve) => { resolveSlow = resolve })
      vi.mocked(getQuickSessionRequest).mockImplementationOnce(() => slowRequest)
      const { store, wrapper } = mountChat(first)
      store.$patch({
        listState: {
          items: [first, cachedSecond],
          page: 1, pageSize: 20, total: 2, totalPages: 1, hasNext: false, loading: false, error: '',
        },
      })
      await vi.advanceTimersByTimeAsync(0)
      expect(wrapper.find('.session-chat-pane__state--overlay').exists()).toBe(false)

      await wrapper.setProps({ sessionId: slowThird.id })
      await vi.advanceTimersByTimeAsync(20)
      expect(wrapper.find('.session-chat-pane__state--overlay').exists()).toBe(false)

      await vi.advanceTimersByTimeAsync(200)
      expect(wrapper.find('.session-chat-pane__state--overlay').exists()).toBe(true)

      resolveSlow(slowThird)
      await vi.advanceTimersByTimeAsync(0)
      expect(sessionRuntime.activeTarget.value?.sessionId).toBe(slowThird.id)
      expect(wrapper.find('.session-chat-pane__state--overlay').exists()).toBe(false)

      await wrapper.setProps({ sessionId: cachedSecond.id })
      await vi.advanceTimersByTimeAsync(0)
      expect(sessionRuntime.activeTarget.value?.sessionId).toBe(cachedSecond.id)
      expect(wrapper.find('.session-chat-pane__state--overlay').exists()).toBe(false)
    } finally {
      vi.useRealTimers()
    }
  })

  it('does not overwrite a title that was manually changed before sending', async () => {
    const { store, wrapper } = mountChat(session())
    const rename = vi.spyOn(store, 'renameSession').mockResolvedValue(session({ title: '人工标题', titleSource: 'MANUAL' }))
    await flushPromises()
    store.$patch({
      listState: { items: [session({ title: '人工标题', titleSource: 'MANUAL' })], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' },
    })

    await sessionRuntime.activeTarget.value?.adapter.sendMessage({ sessionID: 'session-1', text: '整理接口' } as never)
    await flushPromises()

    expect(rename).not.toHaveBeenCalled()
  })
})
