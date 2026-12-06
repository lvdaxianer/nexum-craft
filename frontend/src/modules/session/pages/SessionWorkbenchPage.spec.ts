import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it, vi } from 'vitest'
import SessionWorkbenchPage from './SessionWorkbenchPage.vue'
import WorkspaceTerminal from '../components/WorkspaceTerminal.vue'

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

  it('toggles the resource panel and terminal panel independently', async () => {
    window.localStorage.clear()
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.get('.resource-panel').attributes('style')).toContain('display: none')
    expect(wrapper.find('.terminal-panel').attributes('style')).toContain('display: none')

    await wrapper.get('[data-testid="toggle-resources"]').trigger('click')
    expect(wrapper.get('.resource-panel').attributes('style') ?? '').not.toContain('display: none')
    expect(window.localStorage.getItem('nexum.session.leftPanel')).toBe('expanded')

    await wrapper.get('[data-testid="toggle-terminal"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('.terminal-panel').attributes('style') ?? '').not.toContain('display: none')
    expect(wrapper.findComponent(WorkspaceTerminal).exists()).toBe(true)
    expect(window.localStorage.getItem('nexum.session.rightPanel')).toBe('expanded')

    await wrapper.get('[data-testid="toggle-resources"]').trigger('click')
    expect(wrapper.get('.resource-panel').attributes('style')).toContain('display: none')
    expect(wrapper.get('.terminal-panel').attributes('style') ?? '').not.toContain('display: none')
  })

  it('resizes the terminal drawer by dragging its edge and persists the width', async () => {
    window.localStorage.clear()
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await wrapper.get('[data-testid="toggle-terminal"]').trigger('click')

    const handle = wrapper.get('[data-testid="terminal-resize-handle"]')
    await handle.trigger('pointerdown', { clientX: 900 })
    window.dispatchEvent(new PointerEvent('pointermove', { clientX: 600 }))
    window.dispatchEvent(new PointerEvent('pointerup'))
    await wrapper.vm.$nextTick()

    expect(wrapper.get('.terminal-panel').attributes('style')).toContain('width: 424px')
    expect(window.localStorage.getItem('nexum.session.terminalWidth')).toBe('424')

    await handle.trigger('dblclick')
    expect(wrapper.get('.terminal-panel').attributes('style')).toContain('width: 704px')
  })
})
