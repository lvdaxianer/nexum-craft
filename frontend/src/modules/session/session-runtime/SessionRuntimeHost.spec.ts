import { mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { afterEach, describe, expect, it } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import SessionRuntimeHost from './SessionRuntimeHost.vue'
import { sessionRuntime } from './session-runtime'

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

  it('keeps each chat surface mounted while switching the active target', async () => {
    const slot = document.createElement('div')
    slot.id = 'runtime-slot'
    document.body.append(slot)
    const wrapper = mount(SessionRuntimeHost, { attachTo: document.body })
    activeWrapper = wrapper
    const adapter = createAdapter()

    sessionRuntime.activate({ key: 'quick:q1', sessionId: 'runtime-1', adapter, slotSelector: '#runtime-slot' })
    await nextTick()
    const firstElement = slot.querySelector('nexum-chat')

    sessionRuntime.activate({ key: 'quick:q2', sessionId: 'runtime-2', adapter, slotSelector: '#runtime-slot' })
    await nextTick()

    expect(wrapper.findComponent(AgentChatSurface).exists()).toBe(true)
    expect(slot.querySelector('nexum-chat')).toBe(firstElement)
    expect(document.querySelectorAll('nexum-chat')).toHaveLength(2)
    expect([...document.querySelectorAll('nexum-chat')].map((item) => item.getAttribute('session-id'))).toEqual(['runtime-1', 'runtime-2'])

    sessionRuntime.deactivate()
    await nextTick()

    expect(wrapper.findComponent(AgentChatSurface).exists()).toBe(true)
    expect(document.querySelectorAll('nexum-chat')).toHaveLength(2)
    expect([...document.querySelectorAll('nexum-chat')].map((item) => item.getAttribute('session-id'))).toEqual(['runtime-1', 'runtime-2'])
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
})
