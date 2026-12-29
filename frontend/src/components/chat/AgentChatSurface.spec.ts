import { flushPromises, mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import AgentChatSurface from './AgentChatSurface.vue'
import surfaceSource from './AgentChatSurface.vue?raw'

describe('AgentChatSurface', () => {
  it('does not mount the nexum-chat element before an adapter is ready', () => {
    const wrapper = mount(AgentChatSurface, {
      props: {
        sessionId: 'session-1',
        apiBaseUrl: 'http://localhost:4096',
        title: '需求会话',
      },
    })

    expect(wrapper.find('nexum-chat').exists()).toBe(false)
    expect(wrapper.text()).toContain('正在连接云端会话')
  })

  it('registers the nexum-chat element and forwards host attributes once an adapter is ready', () => {
    const adapter = {
      loadHistory: async () => ({ messages: [], total: 0, hasMore: false }),
      loadState: async () => ({ session: { id: 'session-1' }, canContinue: false, canCancel: false, pendingPermissions: [], pendingQuestions: [], lastSequence: 0 }),
      subscribeEvents: async function* () {},
      listSkills: async () => [],
      sendMessage: async () => {},
      replyPermission: async () => {},
      replyQuestion: async () => {},
      cancelQuestion: async () => {},
      cancelRun: async () => {},
      continueRun: async () => {},
      loadPermissionMode: async () => ({ mode: 'ask', extraGrants: 0 }),
      applyPermissionMode: async () => {},
      loadModel: async () => undefined,
    } as unknown as ChatProtocolAdapter
    const wrapper = mount(AgentChatSurface, {
      props: {
        sessionId: 'session-1',
        apiBaseUrl: 'http://localhost:4096',
        title: '需求会话',
        adapter,
      },
    })

    const element = wrapper.get('nexum-chat')
    expect((element.element as unknown as { adapter?: ChatProtocolAdapter }).adapter).toBe(adapter)
    expect(element.attributes('session-id')).toBe('session-1')
    expect(element.attributes('api-base-url')).toBe('http://localhost:4096')
    expect(element.attributes('title')).toBe('需求会话')
    expect(element.attributes('theme')).toBe('light')
    expect(element.attributes('show-header')).toBe('false')
    expect(customElements.get('nexum-chat')).toBeDefined()
  })

  it('forwards a composer disabled hint without hiding the loaded chat surface', async () => {
    const adapter = {
      loadHistory: async () => ({ messages: [], total: 0, hasMore: false }),
      loadState: async () => ({ session: { id: 'session-1' }, canContinue: false, canCancel: false, pendingPermissions: [], pendingQuestions: [], lastSequence: 0 }),
      subscribeEvents: async function* () {},
      listSkills: async () => [],
      sendMessage: async () => {},
      replyPermission: async () => {},
      replyQuestion: async () => {},
      cancelQuestion: async () => {},
      cancelRun: async () => {},
      continueRun: async () => {},
      loadPermissionMode: async () => ({ mode: 'ask', extraGrants: 0 }),
      applyPermissionMode: async () => {},
      loadModel: async () => undefined,
    } as unknown as ChatProtocolAdapter
    const wrapper = mount(AgentChatSurface, {
      props: { sessionId: 'session-1', adapter, composerDisabledHint: 'Skill 正在同步' },
    })
    await nextTick()

    expect((wrapper.get('nexum-chat').element as unknown as { composerDisabledHint?: string }).composerDisabledHint).toBe('Skill 正在同步')
  })

  it('does not re-initialize native history when the chat element is moved within one task', async () => {
    const loadHistory = vi.fn(async () => ({ messages: [], total: 0, hasMore: false }))
    const loadState = vi.fn(async () => ({ session: { id: 'session-1' }, canContinue: false, canCancel: false, pendingPermissions: [], pendingQuestions: [], lastSequence: 0 }))
    const adapter = {
      loadHistory,
      loadState,
      subscribeEvents: async function* () {},
      listSkills: async () => [],
      sendMessage: async () => {},
      replyPermission: async () => {},
      replyQuestion: async () => {},
      cancelQuestion: async () => {},
      cancelRun: async () => {},
      continueRun: async () => {},
      loadPermissionMode: async () => ({ mode: 'ask', extraGrants: 0 }),
      applyPermissionMode: async () => {},
      loadModel: async () => undefined,
    } as unknown as ChatProtocolAdapter
    const firstContainer = document.createElement('div')
    const secondContainer = document.createElement('div')
    document.body.append(firstContainer, secondContainer)
    const wrapper = mount(AgentChatSurface, {
      attachTo: firstContainer,
      props: { sessionId: 'session-move-guard', adapter },
    })
    await flushPromises()
    const historyCalls = loadHistory.mock.calls.length
    const stateCalls = loadState.mock.calls.length
    const chatElement = wrapper.get('nexum-chat').element

    secondContainer.appendChild(chatElement)
    await Promise.resolve()
    await Promise.resolve()
    await flushPromises()

    expect(chatElement.isConnected).toBe(true)
    expect(loadHistory).toHaveBeenCalledTimes(historyCalls)
    expect(loadState).toHaveBeenCalledTimes(stateCalls)
    wrapper.unmount()
    firstContainer.remove()
    secondContainer.remove()
  })

  it('keeps the native chat surface when the session changes', async () => {
    const adapter = {
      loadHistory: async () => ({ messages: [], total: 0, hasMore: false }),
      loadState: async () => ({ session: { id: 'session-1' }, canContinue: false, canCancel: false, pendingPermissions: [], pendingQuestions: [], lastSequence: 0 }),
      subscribeEvents: async function* () {},
      listSkills: async () => [],
      sendMessage: async () => {},
      replyPermission: async () => {},
      replyQuestion: async () => {},
      cancelQuestion: async () => {},
      cancelRun: async () => {},
      continueRun: async () => {},
      loadPermissionMode: async () => ({ mode: 'ask', extraGrants: 0 }),
      applyPermissionMode: async () => {},
      loadModel: async () => undefined,
    } as unknown as ChatProtocolAdapter
    const wrapper = mount(AgentChatSurface, { props: { sessionId: 'session-1', adapter } })
    const firstElement = wrapper.get('nexum-chat').element

    await wrapper.setProps({ sessionId: 'session-2' })

    expect(wrapper.get('nexum-chat').element).toBe(firstElement)
  })
})

describe('AgentChatSurface native composer sizing', () => {
  /**
   * 校验组件样式不再锁死输入框高度，让 1.3.0 原生 96px 高度变量生效。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('does not override the native 96px composer textarea height', () => {
    expect(surfaceSource).not.toMatch(/height:\s*38px/)
    expect(surfaceSource).not.toMatch(/min-height:\s*36px/)
  })
})

describe('AgentChatSurface chat scroll stability', () => {
  it('isolates vertical gestures and prevents transcript reflow from changing scroll height', () => {
    expect(surfaceSource).toMatch(/\.agent-chat-surface :deep\(\.nexum-chat-body\)[\s\S]*touch-action:\s*pan-y/)
    expect(surfaceSource).toMatch(/\.agent-chat-surface :deep\(\.nexum-chat-body\)[\s\S]*overscroll-behavior-y:\s*contain/)
    expect(surfaceSource).toMatch(/\.agent-chat-surface :deep\(\.nexum-chat-body\)[\s\S]*overflow-anchor:\s*none/)
    expect(surfaceSource).toMatch(/\.agent-chat-surface :deep\(\.nexum-chat-item\)[\s\S]*content-visibility:\s*visible/)
  })
})
