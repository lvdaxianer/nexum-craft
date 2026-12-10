import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import ProjectDrawer from './ProjectDrawer.vue'

const pushMock = vi.hoisted(() => vi.fn())
vi.mock('vue-router', () => ({
  useRoute: () => ({ params: {}, query: {} }),
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}))

describe('ProjectDrawer', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    pushMock.mockClear()
  })

  function mountDrawer(projectId = 'project-nexum') {
    return mount(ProjectDrawer, {
      props: { projectId },
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
  }

  it('renders three tabs and derives the workspace count from the workspace store', () => {
    const wrapper = mountDrawer()

    expect(wrapper.text()).toContain('工作区3')
    expect(wrapper.text()).toContain('成员')
    expect(wrapper.text()).toContain('项目设置')
    expect(wrapper.findAll('.workspace-row')).toHaveLength(3)
  })

  it('loads project detail and scoped workspaces when opened', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    mountDrawer()
    await flushPromises()

    expect(requestSpy.mock.calls.some(([request]) => request.path === '/projects/project-nexum')).toBe(true)
    expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces' && request.query?.projectId === 'project-nexum')).toBe(true)
  })

  it('enters a workspace session from the row action', async () => {
    const wrapper = mountDrawer()

    await wrapper.findAll('.workspace-row')[0].findAll('button').find((button) => button.text() === '进入')?.trigger('click')

    expect(pushMock).toHaveBeenCalledWith(expect.stringMatching(/^\/workspaces\/.+\/session$/))
  })

  it('archives an active workspace and restores it from the archived view', async () => {
    const wrapper = mountDrawer()
    await flushPromises()

    await wrapper.get('[data-testid="drawer-archive-workspace-main"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('工作区2'))

    await wrapper.get('[data-testid="filter-archived"]').trigger('click')
    expect(wrapper.text()).toContain('主线开发')
    await wrapper.get('[data-testid="drawer-restore-workspace-main"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('已归档 0'))

    await wrapper.get('[data-testid="filter-active"]').trigger('click')
    expect(wrapper.text()).toContain('工作区3')
  })

  it('only allows deleting archived workspaces and asks for confirmation', async () => {
    const wrapper = mountDrawer()
    await flushPromises()

    expect(wrapper.find('[data-testid="drawer-delete-workspace-main"]').exists()).toBe(false)

    await wrapper.get('[data-testid="drawer-archive-workspace-main"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('工作区2'))
    await wrapper.get('[data-testid="filter-archived"]').trigger('click')

    await wrapper.get('[data-testid="drawer-delete-workspace-main"]').trigger('click')
    expect(wrapper.text()).toContain('确认删除')

    await wrapper.findAll('button').find((button) => button.text() === '取消')?.trigger('click')
    expect(wrapper.find('.workspace-row__confirm').exists()).toBe(false)
  })

  it('archives the project from the settings tab lifecycle block', async () => {
    const wrapper = mountDrawer()
    await flushPromises()

    await wrapper.get('[data-tab="settings"]').trigger('click')
    expect(wrapper.text()).toContain('进行中')

    await wrapper.get('[data-testid="drawer-project-lifecycle"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[data-testid="drawer-project-lifecycle"]').text()).toContain('恢复项目'))
    expect(wrapper.text()).toContain('已归档')
  })

  it('only exposes project deletion after archiving and closes after confirmation', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    await wrapper.get('[data-tab="settings"]').trigger('click')

    expect(wrapper.find('[data-testid="drawer-delete-project"]').exists()).toBe(false)

    await wrapper.get('[data-testid="drawer-project-lifecycle"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="drawer-delete-project"]').exists()).toBe(true))

    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    await wrapper.get('[data-testid="drawer-delete-project"]').trigger('click')
    expect(wrapper.get('[data-testid="drawer-project-delete-confirm"]').text()).toContain('确认删除')
    await wrapper.get('[data-testid="drawer-confirm-project-delete"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.emitted('deleted')).toEqual([['project-nexum']]))

    expect(wrapper.emitted('close')).toEqual([[]])
    expect(requestSpy.mock.calls.some(([request]) => request.method === 'DELETE' && request.path === '/projects/project-nexum')).toBe(true)
  })

  it('keeps the archived project and shows an action error when deletion fails', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    await wrapper.get('[data-tab="settings"]').trigger('click')
    await wrapper.get('[data-testid="drawer-project-lifecycle"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="drawer-delete-project"]').exists()).toBe(true))

    mockApiControl.failNext('/projects/project-nexum', new ApiError(409, 'PROJECT_DELETE_FAILED', '项目删除失败'))
    await wrapper.get('[data-testid="drawer-delete-project"]').trigger('click')
    await wrapper.get('[data-testid="drawer-confirm-project-delete"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[role="alert"]').text()).toContain('项目删除失败'))

    expect(wrapper.find('[data-testid="project-drawer"]').exists()).toBe(true)
    expect(wrapper.emitted('deleted')).toBeUndefined()
  })

  it('renders the mocked project members in the members tab', async () => {
    const wrapper = mountDrawer()

    await wrapper.get('[data-tab="members"]').trigger('click')

    expect(wrapper.get('[data-testid="member-list"]').text()).toContain('林墨')
    expect(wrapper.text()).toContain('负责人')
  })

  it('opens the create form inside the drawer with the project preset', async () => {
    const wrapper = mountDrawer()
    await flushPromises()

    await wrapper.get('[data-testid="drawer-create-workspace"]').trigger('click')

    expect(wrapper.find('[data-testid="drawer-create-panel"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('所属项目')
  })
})
