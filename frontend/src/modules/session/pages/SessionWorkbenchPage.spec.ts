import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it, vi } from 'vitest'
import SessionWorkbenchPage from './SessionWorkbenchPage.vue'

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { id: 'workspace-main' }, query: {} }),
}))

describe('SessionWorkbenchPage', () => {
  it('opens a recoverable cloud session for the workspace', () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.text()).toContain('云端会话')
    expect(wrapper.text()).toContain('工作区资源')
    expect(wrapper.text()).toContain('服务端持久化')
    expect(wrapper.findComponent({ name: 'AgentPanel' }).exists()).toBe(true)
    expect(wrapper.text()).toContain('workspace-main')
  })
})
