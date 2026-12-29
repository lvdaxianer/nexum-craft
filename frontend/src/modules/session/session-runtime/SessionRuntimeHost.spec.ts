import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { afterEach, describe, expect, it } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import SessionRuntimeHost from './SessionRuntimeHost.vue'
import { sessionRuntime, sessionRuntimeAdapter } from './session-runtime'

function createAdapter(): ChatProtocolAdapter {
  return {
    loadHistory: async () => ({ messages: [], total: 0, hasMore: false }),
    loadState: async () => ({ session: { id: 'runtime-1' }, canContinue: false, canCancel: false, pendingPermissions: [], pendingQuestions: [], lastSequence: 0 }),
    subscribeEvents: async function* () {},
    listSkills: async () => [],
    sendMessage: async () => undefined,
    replyPermission: async () => undefined,
    replyQuestion: async () => undefined,
    cancelQuestion: async () => undefined,
    cancelRun: async () => undefined,
    continueRun: async () => undefined,
  } as unknown as ChatProtocolAdapter
}

describe('SessionRuntimeHost', () => {
  let activeWrapper: ReturnType<typeof mount> | null = null

  afterEach(() => {
    activeWrapper?.unmount()
    activeWrapper = null
    sessionRuntime.deactivate()
    document.querySelector('#runtime-slot')?.remove()
    document.querySelector('#session-runtime-stash')?.remove()
  })

  it('mounts only the active chat surface while switching targets', async () => {
    const slot = document.createElement('div')
    slot.id = 'runtime-slot'
    document.body.append(slot)
    const wrapper = mount(SessionRuntimeHost, { attachTo: document.body })
    activeWrapper = wrapper
    const adapter = createAdapter()

    sessionRuntime.activate({ key: 'quick:q1', sessionId: 'runtime-1', adapter, slotSelector: '#runtime-slot' })
    await nextTick()
    sessionRuntime.activate({ key: 'quick:q2', sessionId: 'runtime-2', adapter, slotSelector: '#runtime-slot' })
    await nextTick()

    expect(wrapper.findComponent(AgentChatSurface).exists()).toBe(true)
    expect(document.querySelectorAll('nexum-chat')).toHaveLength(1)
    expect(document.querySelector('nexum-chat')?.getAttribute('session-id')).toBe('runtime-2')

    sessionRuntime.deactivate()
    await nextTick()

    expect(wrapper.findComponent(AgentChatSurface).exists()).toBe(false)
    expect(document.querySelectorAll('nexum-chat')).toHaveLength(0)
  })

  it('moves the same chat surface to the persistent stash while the route slot is absent', async () => {
    const slot = document.createElement('div')
    slot.id = 'runtime-slot'
    const stash = document.createElement('div')
    stash.id = 'session-runtime-stash'
    document.body.append(slot, stash)
    const wrapper = mount(SessionRuntimeHost, { attachTo: document.body })
    activeWrapper = wrapper
    const adapter = createAdapter()

    sessionRuntime.activate({ key: 'quick:q1', sessionId: 'runtime-1', adapter, slotSelector: '#runtime-slot' })
    await nextTick()

    slot.remove()
    await nextTick()
    await nextTick()
    await new Promise((resolve) => setTimeout(resolve, 0))
    await nextTick()

    expect(wrapper.findComponent(AgentChatSurface).exists()).toBe(true)
    expect(stash.querySelector('nexum-chat')).not.toBeNull()
    expect(wrapper.findAllComponents(AgentChatSurface)).toHaveLength(1)
    expect(document.querySelectorAll('nexum-chat')).toHaveLength(1)
    expect(document.querySelector('nexum-chat')?.getAttribute('session-id')).toBe('runtime-1')
  })

  it('moves the same host element into a replacement route slot with the same id', async () => {
    const stash = document.createElement('div')
    stash.id = 'session-runtime-stash'
    const firstSlot = document.createElement('div')
    firstSlot.id = 'session-runtime-slot'
    document.body.append(stash, firstSlot)
    const wrapper = mount(SessionRuntimeHost, { attachTo: document.body })
    activeWrapper = wrapper
    sessionRuntime.activate({
      key: 'quick:q1',
      sessionId: 'runtime-1',
      adapter: createAdapter(),
      slotSelector: '#session-runtime-slot',
    })
    const settle = async () => {
      await nextTick()
      await new Promise((resolve) => setTimeout(resolve, 0))
      await nextTick()
    }
    await settle()
    const hostElement = firstSlot.querySelector('.session-runtime-host')
    expect(hostElement).not.toBeNull()

    firstSlot.remove()
    const secondSlot = document.createElement('div')
    secondSlot.id = 'session-runtime-slot'
    document.body.append(secondSlot)
    await settle()
    await settle()

    expect(document.querySelectorAll('.session-runtime-host')).toHaveLength(1)
    expect(secondSlot.querySelector('.session-runtime-host')).toBe(hostElement)
    expect(hostElement?.isConnected).toBe(true)
  })

  it('reuses the same nexum-chat element across session switches and only remounts on manual reload token', async () => {
    const slot = document.createElement('div')
    slot.id = 'runtime-slot'
    document.body.append(slot)
    const wrapper = mount(SessionRuntimeHost, { attachTo: document.body })
    activeWrapper = wrapper
    const firstAdapter = createAdapter()
    const secondAdapter = createAdapter()

    sessionRuntime.activate({ key: 'quick:q1', sessionId: 'runtime-1', adapter: firstAdapter, slotSelector: '#runtime-slot' })
    await nextTick()
    const initialChatEl = document.querySelector('nexum-chat')
    expect(initialChatEl).not.toBeNull()

    sessionRuntime.activate({ key: 'quick:q2', sessionId: 'runtime-2', adapter: secondAdapter, slotSelector: '#runtime-slot' })
    await nextTick()

    // 切会话不销毁 Web Component 实例，仅更新 session-id，adapter 引用保持为稳定代理
    expect(document.querySelector('nexum-chat')).toBe(initialChatEl)
    expect(initialChatEl?.getAttribute('session-id')).toBe('runtime-2')
    const stateSpy = vi.spyOn(secondAdapter, 'loadState')
    await sessionRuntimeAdapter.loadState('runtime-2')
    expect(stateSpy).toHaveBeenCalled()

    sessionRuntime.activate({
      key: 'quick:q2', sessionId: 'runtime-2', adapter: secondAdapter, slotSelector: '#runtime-slot', manualReloadToken: 1,
    })
    await nextTick()
    expect(document.querySelector('nexum-chat')).not.toBe(initialChatEl)
  })
})
