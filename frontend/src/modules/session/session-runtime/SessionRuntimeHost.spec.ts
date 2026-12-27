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
  afterEach(() => {
    sessionRuntime.deactivate()
    document.querySelector('#runtime-slot')?.remove()
  })

  it('keeps one chat surface while switching the active target', async () => {
    const slot = document.createElement('div')
    slot.id = 'runtime-slot'
    document.body.append(slot)
    const wrapper = mount(SessionRuntimeHost, { attachTo: document.body })
    const adapter = createAdapter()

    sessionRuntime.activate({ key: 'quick:q1', sessionId: 'runtime-1', adapter, slotSelector: '#runtime-slot' })
    await nextTick()
    const firstElement = slot.querySelector('nexum-chat')

    sessionRuntime.activate({ key: 'quick:q2', sessionId: 'runtime-2', adapter, slotSelector: '#runtime-slot' })
    await nextTick()

    expect(wrapper.findComponent(AgentChatSurface).exists()).toBe(true)
    expect(slot.querySelector('nexum-chat')).toBe(firstElement)
    expect(document.querySelectorAll('nexum-chat')).toHaveLength(1)
    expect(slot.querySelector('nexum-chat')?.getAttribute('session-id')).toBe('runtime-2')

    sessionRuntime.deactivate()
    await nextTick()

    expect(wrapper.findComponent(AgentChatSurface).exists()).toBe(true)
    expect(document.querySelectorAll('nexum-chat')).toHaveLength(1)
    expect(document.querySelector('nexum-chat')?.getAttribute('session-id')).toBe('')
  })
})
