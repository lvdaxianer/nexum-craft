import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useSessionStore } from '../stores/session.store'
import SessionListPane from './SessionListPane.vue'

describe('SessionListPane', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps a recoverable error state and reloads the list after retry', async () => {
    mockApiControl.failNext('/sessions', new ApiError(503, 'SESSION_LIST_UNAVAILABLE', '暂时无法读取会话'))
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    await store.loadSessions()

    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: '', archived: false, searchQuery: '', createPending: false },
      global: { plugins: [pinia] },
    })
    expect(wrapper.get('[role="alert"]').text()).toContain('暂时无法读取会话')

    await wrapper.get('[role="alert"] button').trigger('click')
    await vi.waitFor(() => expect(wrapper.findAll('.session-row')).toHaveLength(1))

    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.findAll('.session-row')).toHaveLength(1)
  })
})
