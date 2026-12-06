import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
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
