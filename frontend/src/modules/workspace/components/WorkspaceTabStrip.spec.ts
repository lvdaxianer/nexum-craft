import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import WorkspaceTabStrip from './WorkspaceTabStrip.vue'

const pushMock = vi.hoisted(() => vi.fn())
vi.mock('vue-router', () => ({
  useRoute: () => ({ params: {}, query: {} }),
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}))

describe('WorkspaceTabStrip', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    pushMock.mockClear()
  })

  function mountStrip(workspaceId = 'workspace-main') {
    return mount(WorkspaceTabStrip, {
      props: { workspaceId },
      global: { plugins: [createPinia()], stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
  }

  it('lists non-archived workspaces of the same project and marks the current one', async () => {
    const wrapper = mountStrip()
    await vi.waitFor(() => expect(wrapper.findAll('.ws-tab').length).toBe(3))

    const strip = wrapper.get('[data-testid="workspace-tab-strip"]')
    const tabIds = strip.findAll('.ws-tab').map((tab) => tab.attributes('data-testid'))
    expect(tabIds).toHaveLength(3)
    expect(tabIds).toContain('workspace-tab-workspace-queue')
    expect(tabIds).toContain('workspace-tab-workspace-main')
    expect(tabIds).toContain('workspace-tab-workspace-auth')
    expect(strip.get('[data-testid="workspace-tab-workspace-main"]').attributes('aria-current')).toBe('page')
    expect(strip.get('[data-testid="workspace-tab-workspace-main"]').text()).toContain('develop')
    expect(strip.text()).not.toContain('空白实验')
    expect(strip.text()).toMatch(/\/3$/)
  })

  it('keeps the strip visible with a single workspace so new ones can be created', async () => {
    const wrapper = mountStrip('workspace-payment')
    const strip = wrapper.find('[data-testid="workspace-tab-strip"]')
    await vi.waitFor(() => expect(strip.findAll('.ws-tab').length).toBeGreaterThanOrEqual(1))
    expect(strip.find('[data-testid="workspace-tab-new"]').exists()).toBe(true)
  })

  it('hides the strip when the project has no visible workspace', async () => {
    const wrapper = mountStrip('workspace-lab')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-tab-strip"]').exists()).toBe(false))
  })

  it('switches session route when clicking another workspace tab', async () => {
    const wrapper = mountStrip()
    await vi.waitFor(() => expect(wrapper.findAll('.ws-tab').length).toBe(3))

    await wrapper.get('[data-testid="workspace-tab-workspace-auth"]').trigger('click')

    expect(pushMock).toHaveBeenCalledWith('/workspaces/workspace-auth/session')
  })

  it('prevents the browser menu on a workspace tab and emits its position', async () => {
    const wrapper = mountStrip()
    await vi.waitFor(() => expect(wrapper.findAll('.ws-tab').length).toBe(3))

    const event = new MouseEvent('contextmenu', { bubbles: true, cancelable: true, clientX: 120, clientY: 80 })
    const prevented = vi.spyOn(event, 'preventDefault')
    wrapper.get('[data-testid="workspace-tab-workspace-main"]').element.dispatchEvent(event)

    expect(prevented).toHaveBeenCalled()
    expect(wrapper.emitted('contextmenu')).toEqual([[{ workspaceId: 'workspace-main', x: 120, y: 80 }]])
  })
})
