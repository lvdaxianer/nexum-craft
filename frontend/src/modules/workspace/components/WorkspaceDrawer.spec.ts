import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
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

  it('uploads multiple selected materials and keeps each successful result visible', async () => {
    const wrapper = mountDrawer()
    const input = wrapper.get('[data-testid="material-upload"] input[type="file"]')
    const files = [
      new File(['需求正文'], '原始需求.md', { type: 'text/markdown' }),
      new File(['接口内容'], '接口.txt', { type: 'text/plain' }),
    ]
    Object.defineProperty(input.element, 'files', { value: files })

    await input.trigger('change')
    expect(wrapper.text()).toContain('待上传 2 个文件')

    await wrapper.get('[data-testid="material-upload-submit"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('已上传'))

    expect(wrapper.text()).toContain('原始需求.md')
    expect(wrapper.text()).toContain('接口.txt')
    expect(wrapper.text()).toContain('已上传')
    expect(wrapper.find('[data-testid="material-upload-submit"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="convert-requirement"]').attributes('disabled')).toBeUndefined()
  })

  it('keeps failed files actionable and retries only the failed file', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const wrapper = mountDrawer()
    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.method === 'GET' && request.path === '/workspaces/workspace-main/materials')).toBe(true))
    await vi.waitFor(() => expect(wrapper.findAll('.material-status')).toHaveLength(0))
    const input = wrapper.get('[data-testid="material-upload"] input[type="file"]')
    const file = new File(['需求正文'], '失败后重试.md', { type: 'text/markdown' })
    Object.defineProperty(input.element, 'files', { value: [file] })
    mockApiControl.failNext('/workspaces/workspace-main/materials', new ApiError(503, 'NETWORK_ERROR', '上传服务暂时不可用'))

    await input.trigger('change')
    await wrapper.get('[data-testid="material-upload-submit"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('上传服务暂时不可用'))
    expect(wrapper.findAll('[data-testid="material-retry-失败后重试.md"]')).toHaveLength(1)

    await wrapper.get('[data-testid="material-retry-失败后重试.md"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('已上传'))
    const materialRequests = requestSpy.mock.calls.filter(([request]) => request.path === '/workspaces/workspace-main/materials')
    expect(materialRequests).toHaveLength(3)
    expect((materialRequests.at(-1)?.[0].body as FormData).getAll('files')).toHaveLength(1)
  })

  it('disables the batch submit action while a slow upload is in flight', async () => {
    mockApiControl.setDelay(80)
    const wrapper = mountDrawer()
    const input = wrapper.get('[data-testid="material-upload"] input[type="file"]')
    const file = new File(['慢请求'], '慢请求.md', { type: 'text/markdown' })
    Object.defineProperty(input.element, 'files', { value: [file] })
    await input.trigger('change')

    const submit = wrapper.get('[data-testid="material-upload-submit"]')
    await submit.trigger('click')
    expect(wrapper.get('[data-testid="material-upload-submit"]').attributes('disabled')).toBeDefined()
    await vi.waitFor(() => expect(wrapper.text()).toContain('已上传'))
  })

  it('reads uploaded materials again when the drawer is mounted after refresh', async () => {
    const first = mountDrawer()
    const input = first.get('[data-testid="material-upload"] input[type="file"]')
    const file = new File(['需求正文'], '刷新后可见.md', { type: 'text/markdown' })
    Object.defineProperty(input.element, 'files', { value: [file] })
    await input.trigger('change')
    await first.get('[data-testid="material-upload-submit"]').trigger('click')
    await vi.waitFor(() => expect(first.text()).toContain('已上传'))
    first.unmount()

    const second = mountDrawer()
    await vi.waitFor(() => expect(second.text()).toContain('刷新后可见.md'))
    expect(window.localStorage.length).toBe(0)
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
