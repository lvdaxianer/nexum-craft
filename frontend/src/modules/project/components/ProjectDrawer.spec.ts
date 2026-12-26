import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { ElMessageBox } from 'element-plus'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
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

  it('opens the shared clone dialog from an active workspace row', async () => {
    const wrapper = mountDrawer()
    await flushPromises()

    await wrapper.get('[data-testid="drawer-clone-workspace-main"]').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('克隆工作区')
    expect(wrapper.find('[data-testid="clone-branch-select"]').exists()).toBe(true)
  })

  it('reflects a store rename in the project workspace row', async () => {
    const wrapper = mountDrawer()
    await flushPromises()

    await useWorkspaceStore().renameWorkspace('workspace-main', '项目抽屉新名称')

    expect(wrapper.find('.workspace-row').text()).toContain('项目抽屉新名称')
  })

  it('shows a workspace-only clone mode when the project has no Git source', async () => {
    const wrapper = mountDrawer('project-payment')
    await flushPromises()

    await wrapper.get('[data-testid="drawer-clone-workspace-payment"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="clone-branch-select"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('不会执行 Git Clone 或切换分支')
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

  it('asks for confirmation before deleting an active workspace', async () => {
    const wrapper = mountDrawer()
    await flushPromises()

    await wrapper.get('[data-testid="drawer-delete-workspace-main"]').trigger('click')
    expect(wrapper.text()).toContain('会永久删除“主线开发”的会话、消息、任务、快照、版本、资料、产物和代码目录')

    await wrapper.findAll('button').find((button) => button.text() === '取消')?.trigger('click')
    expect(wrapper.find('.workspace-row__confirm').exists()).toBe(false)
  })

  it('deletes an active workspace only after confirmation and sends the destructive marker', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    const requestSpy = vi.spyOn(mockApiTransport, 'request')

    await wrapper.get('[data-testid="drawer-delete-workspace-main"]').trigger('click')
    await wrapper.findAll('button').find((button) => button.text() === '确认删除')?.trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('工作区2'))

    const request = requestSpy.mock.calls.find(([item]) => item.method === 'DELETE' && item.path === '/workspaces/workspace-main')?.[0]
    expect(request?.body).toEqual({ confirmation: 'DELETE_WORKSPACE' })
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

  it('edits active project metadata and updates the drawer title after saving', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    await wrapper.get('[data-tab="settings"]').trigger('click')

    await wrapper.get('[data-testid="drawer-edit-project"]').trigger('click')
    await wrapper.get('[data-testid="drawer-project-name-input"]').setValue('新的项目名称')
    await wrapper.get('[data-testid="drawer-project-description-input"]').setValue('新的项目描述')
    await wrapper.get('[data-testid="drawer-project-context-input"]').setValue('新的项目上下文')
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    await wrapper.get('[data-testid="drawer-save-project"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[data-testid="project-drawer"]').text()).toContain('新的项目名称'))

    expect(wrapper.find('[data-testid="drawer-edit-project"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('新的项目描述')
    expect(wrapper.text()).toContain('新的项目上下文')
    expect(wrapper.find('[data-testid="drawer-project-name-input"]').exists()).toBe(false)
    expect(requestSpy.mock.calls.find(([request]) => request.method === 'PATCH' && request.path === '/projects/project-nexum/metadata')?.[0].body).toEqual({
      name: '新的项目名称',
      description: '新的项目描述',
      context: '新的项目上下文',
    })
  })

  it('keeps the editor open with the draft when project metadata save fails', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    await new Promise((resolve) => window.setTimeout(resolve, 0))
    await wrapper.get('[data-tab="settings"]').trigger('click')
    await wrapper.get('[data-testid="drawer-edit-project"]').trigger('click')
    await wrapper.get('[data-testid="drawer-project-name-input"]').setValue('待重试的项目名称')
    await wrapper.get('[data-testid="drawer-project-description-input"]').setValue('待重试的项目描述')
    await wrapper.get('[data-testid="drawer-project-context-input"]').setValue('待重试的项目上下文')

    mockApiControl.failNext('/projects/project-nexum/metadata', new ApiError(409, 'PROJECT_UPDATE_FAILED', '项目名称已存在'))
    await wrapper.get('[data-testid="drawer-save-project"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[role="alert"]').text()).toContain('项目名称已存在'))

    expect(wrapper.get('[data-testid="drawer-project-name-input"]').element).toHaveProperty('value', '待重试的项目名称')
    expect(wrapper.get('[data-testid="drawer-project-description-input"]').element).toHaveProperty('value', '待重试的项目描述')
    expect(wrapper.get('[data-testid="drawer-project-context-input"]').element).toHaveProperty('value', '待重试的项目上下文')
  })

  it('does not send a second update while the first save is pending', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    await wrapper.get('[data-tab="settings"]').trigger('click')
    await wrapper.get('[data-testid="drawer-edit-project"]').trigger('click')
    await wrapper.get('[data-testid="drawer-project-name-input"]').setValue('慢请求项目')
    mockApiControl.setDelay(40)
    const requestSpy = vi.spyOn(mockApiTransport, 'request')

    const firstSave = wrapper.get('[data-testid="drawer-save-project"]').trigger('click')
    await wrapper.get('[data-testid="drawer-save-project"]').trigger('click')
    await firstSave
    await vi.waitFor(() => expect(wrapper.find('[data-testid="drawer-project-name-input"]').exists()).toBe(false))

    expect(requestSpy.mock.calls.filter(([request]) => request.method === 'PATCH' && request.path === '/projects/project-nexum/metadata')).toHaveLength(1)
  })

  it('keeps archived project metadata read-only', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    await wrapper.get('[data-tab="settings"]').trigger('click')
    await wrapper.get('[data-testid="drawer-project-lifecycle"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[data-testid="drawer-project-lifecycle"]').text()).toContain('恢复项目'))

    expect(wrapper.find('[data-testid="drawer-edit-project"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="drawer-project-name-input"]').exists()).toBe(false)
  })

  it('only exposes project deletion after archiving and closes after confirmation', async () => {
    const wrapper = mountDrawer()
    await flushPromises()
    await wrapper.get('[data-tab="settings"]').trigger('click')

    expect(wrapper.find('[data-testid="drawer-delete-project"]').exists()).toBe(false)

    await wrapper.get('[data-testid="drawer-project-lifecycle"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="drawer-delete-project"]').exists()).toBe(true))

    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const confirmSpy = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    await wrapper.get('[data-testid="drawer-delete-project"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.emitted('deleted')).toEqual([['project-nexum']]))
    expect(confirmSpy).toHaveBeenCalledWith(
      expect.stringContaining('不可恢复'),
      '确认删除项目？',
      expect.objectContaining({ type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }),
    )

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
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    await wrapper.get('[data-testid="drawer-delete-project"]').trigger('click')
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
