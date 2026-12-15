import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import WorkspaceDrawer from './WorkspaceDrawer.vue'

const pushMock = vi.hoisted(() => vi.fn())
vi.mock('vue-router', () => ({
  useRoute: () => ({ params: {}, query: {} }),
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}))

describe('WorkspaceDrawer', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    window.localStorage.clear()
    pushMock.mockClear()
  })

  function mountDrawer(workspaceId = 'workspace-main') {
    return mount(WorkspaceDrawer, {
      props: { workspaceId },
      global: { plugins: [createPinia()], stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
  }

  it('shows the workspace path, branch, and workbench entries', () => {
    const wrapper = mountDrawer()

    expect(wrapper.text()).toContain('/data/nexum/projects/nexum/workspaces/main')
    expect(wrapper.text()).toContain('develop')
    expect(wrapper.text()).toContain('进入会话')
    expect(wrapper.text()).toContain('Coding 工作台')
  })

  it('loads workspace detail and snapshots when opened', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    mountDrawer()

    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces/workspace-main')).toBe(true))
    expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces/workspace-main/snapshots')).toBe(true)
  })

  it('locks the first uploaded material and keeps the convert action available', async () => {
    const wrapper = mountDrawer()
    const input = wrapper.get('[data-testid="material-upload"] input[type="file"]')
    const file = new File(['需求正文'], '原始需求.md', { type: 'text/markdown' })
    Object.defineProperty(input.element, 'files', { value: [file] })

    await input.trigger('change')

    expect(wrapper.text()).toContain('原始需求.md')
    expect(wrapper.text()).toContain('已上传')
    expect(wrapper.find('[data-testid="material-upload"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="convert-requirement"]').attributes('disabled')).toBeUndefined()
  })

  it('requires confirmation before deleting the workspace', async () => {
    const wrapper = mountDrawer()

    await wrapper.get('[data-testid="drawer-delete-workspace"]').trigger('click')

    expect(wrapper.text()).toContain('确认删除工作区？')
  })

  it('opens the version drawer above the workspace drawer and returns to it on close', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const wrapper = mountDrawer()

    await wrapper.get('[data-testid="workspace-version-entry"]').trigger('click')

    expect(wrapper.find('[data-testid="workspace-drawer"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="workspace-version-drawer"]').exists()).toBe(true)
    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces/workspace-main/versions')).toBe(true))

    await wrapper.get('[data-testid="workspace-version-drawer"] .app-drawer__close').trigger('click')

    expect(wrapper.find('[data-testid="workspace-version-drawer"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="workspace-drawer"]').exists()).toBe(true)
  })
})
