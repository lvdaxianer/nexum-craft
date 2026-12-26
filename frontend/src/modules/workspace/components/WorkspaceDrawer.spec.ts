import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { resetMockApi, mockApiControl, mockApiTransport } from '@/api/mock-api'
import WorkspaceCard from './WorkspaceCard.vue'
import WorkspaceDrawer from './WorkspaceDrawer.vue'
import WorkspaceTaskStatus from './WorkspaceTaskStatus.vue'

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: {}, query: {} }),
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
}))

describe('WorkspaceDrawer', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    window.localStorage.clear()
  })

  function mountDrawer(workspaceId = 'workspace-main') {
    return mount(WorkspaceDrawer, {
      props: { workspaceId },
      global: { plugins: [createPinia()], stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
  }

  it('shows the workspace path and branch without workbench shortcut buttons or lower panels', () => {
    const wrapper = mountDrawer()

    expect(wrapper.text()).toContain('/data/nexum/projects/nexum/workspaces/main')
    expect(wrapper.text()).toContain('develop')
    expect(wrapper.text()).not.toContain('进入会话')
    expect(wrapper.text()).not.toContain('打开编辑器')
    expect(wrapper.find('[data-testid="material-upload"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('自动同步')
    expect(wrapper.text()).not.toContain('工作区快照')
  })

  it('loads workspace detail when opened', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    mountDrawer()

    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces/workspace-main')).toBe(true))
  })

  it('requires confirmation before deleting the workspace', async () => {
    const wrapper = mountDrawer()

    await wrapper.get('[data-testid="drawer-delete-workspace"]').trigger('click')

    expect(wrapper.text()).toContain('确认删除工作区？')
    expect(wrapper.text()).toContain('会话、消息、任务、快照、版本、资料、产物和代码目录')
  })

  it('sends the explicit deletion confirmation after the user confirms', async () => {
    const wrapper = mountDrawer()
    const requestSpy = vi.spyOn(mockApiTransport, 'request')

    await wrapper.get('[data-testid="drawer-delete-workspace"]').trigger('click')
    await wrapper.get('[data-testid="action-confirm-submit"]').trigger('click')

    await vi.waitFor(() => expect(wrapper.emitted('deleted')).toEqual([[]]))
    const request = requestSpy.mock.calls.find(([item]) => item.method === 'DELETE' && item.path === '/workspaces/workspace-main')?.[0]
    expect(request?.body).toEqual({ confirmation: 'DELETE_WORKSPACE' })
  })

  it('no longer renders the requirement conversion entry or task status in drawer and card', () => {
    const wrapper = mountDrawer()

    expect(wrapper.text()).not.toContain('转换需求文档')
    expect(wrapper.find('[data-testid="convert-requirement"]').exists()).toBe(false)
    expect(wrapper.findComponent(WorkspaceTaskStatus).exists()).toBe(false)

    const card = mount(WorkspaceCard, {
      props: { workspaceId: 'workspace-main' },
      global: { plugins: [createPinia()], stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
    expect(card.findComponent(WorkspaceTaskStatus).exists()).toBe(false)
    expect(card.find('[data-task-status]').exists()).toBe(false)
  })
})
