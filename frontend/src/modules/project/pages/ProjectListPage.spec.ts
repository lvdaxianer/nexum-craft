import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { useProjectStore } from '../stores/project.store'
import ProjectListPage from './ProjectListPage.vue'

const { routeState, routerReplace } = vi.hoisted(() => ({
  routeState: { params: {}, query: {} as Record<string, string | undefined> },
  routerReplace: vi.fn(),
}))

vi.mock('vue-router', () => ({
  useRoute: () => routeState,
  useRouter: () => ({ push: vi.fn(), replace: routerReplace }),
}))

describe('ProjectListPage', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    resetMockApi()
    mockApiControl.setDelay(0)
    routeState.query = {}
    routerReplace.mockReset()
  })

  it('restores the name keyword from the URL and filters project cards', async () => {
    routeState.query = { like: 'nexum', source: 'keep' }
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()

    const keywordInput = wrapper.get('input[data-testid="project-keyword-input"]').element as HTMLInputElement
    expect(keywordInput.value).toBe('nexum')
    await vi.waitFor(() => expect(wrapper.findAll('.project-card')).toHaveLength(1))
    expect(wrapper.text()).toContain('Nexum Craft 平台')
    expect(wrapper.text()).not.toContain('支付流程探索')
    expect(wrapper.get('[data-testid="project-materials-project-nexum"]').attributes('to')).toBe('/projects/project-nexum/materials')
  })

  it('requests the first active project page with the default page size', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()

    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'GET',
      path: '/projects',
      query: expect.objectContaining({ page: 1, size: 10, archived: false }),
    }))
  })

  it('loads cards and summary independently and retries only the failed summary', async () => {
    mockApiControl.failNext('/projects/summary', new ApiError(503, 'SUMMARY_UNAVAILABLE', '汇总接口失败'))
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()
    expect(wrapper.findAll('.project-card')).toHaveLength(3)
    expect(wrapper.get('[data-testid="project-summary-error"]').text()).toContain('汇总接口失败')
    const listCallsBeforeRetry = requestSpy.mock.calls.filter(([request]) => request.path === '/projects').length

    await wrapper.get('[data-testid="project-summary-retry"]').trigger('click')
    await flushPromises()

    expect(requestSpy.mock.calls.filter(([request]) => request.path === '/projects').length).toBe(listCallsBeforeRetry)
    expect(requestSpy.mock.calls.filter(([request]) => request.path === '/projects/summary').length).toBe(2)
  })

  it('renders cards while a slow summary request is still pending', async () => {
    const originalRequest = mockApiTransport.request
    const requestSpy = vi.spyOn(mockApiTransport, 'request').mockImplementation(async (request) => {
      if (request.path === '/projects/summary') await new Promise((resolve) => setTimeout(resolve, 200))
      return originalRequest.call(mockApiTransport, request)
    })
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await vi.waitFor(() => expect(wrapper.findAll('.project-card')).toHaveLength(3))
    expect(wrapper.get('[data-testid="project-filter-active"] strong').text()).toBe('…')
    await vi.waitFor(() => expect(wrapper.get('[data-testid="project-filter-active"] strong').text()).toBe('3'))
    requestSpy.mockRestore()
  })

  it('updates the URL, matches names only, and clears the keyword filter', async () => {
    routeState.query = { source: 'keep' }
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()
    await wrapper.get('input[data-testid="project-keyword-input"]').setValue('payment')
    await vi.waitFor(() => expect(routerReplace).toHaveBeenLastCalledWith({ query: { source: 'keep', like: 'payment' } }))
    await vi.waitFor(() => expect(wrapper.get('.list-empty').text()).toContain('没有匹配的项目'))
    expect(wrapper.text()).not.toContain('支付流程探索')

    await wrapper.get('[data-testid="project-keyword-clear"]').trigger('click')
    await vi.waitFor(() => expect(routerReplace).toHaveBeenLastCalledWith({ query: { source: 'keep', like: undefined } }))
    await vi.waitFor(() => expect(wrapper.findAll('.project-card')).toHaveLength(3))
  })

  it('combines the keyword filter with the archived project tab', async () => {
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()
    const store = useProjectStore()

    await store.archiveProject('project-template')
    await wrapper.get('[data-testid="project-filter-archived"]').trigger('click')
    await wrapper.get('input[data-testid="project-keyword-input"]').setValue('研发')
    await flushPromises()

    await vi.waitFor(() => expect(wrapper.findAll('.project-card')).toHaveLength(1))
    expect(wrapper.text()).toContain('研发模板实验室')
  })

  it('keeps the existing project card mounted during a list refresh', async () => {
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()
    const firstCard = wrapper.find('.project-card').element
    mockApiControl.setDelay(40)

    await wrapper.get('[data-testid="project-refresh"]').trigger('click')

    expect(wrapper.find('.project-card').element).toBe(firstCard)
    expect(wrapper.get('[data-testid="project-refresh"]').text()).toBe('刷新中…')
    await flushPromises()
  })

  it('shows an empty state instead of a blank page when there are no projects', async () => {
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await new Promise((resolve) => setTimeout(resolve, 10))
    const store = useProjectStore()

    store.projectState = []
    await flushPromises()

    expect(wrapper.find('.list-empty').exists()).toBe(true)
    expect(wrapper.text()).toContain('暂无项目')
  })

  it('opens the matching drawer tab from the card dropdown menu', async () => {
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()

    const dropdown = wrapper.find('.project-card').findComponent({ name: 'ElDropdown' })
    dropdown.vm.$emit('command', 'members')
    await flushPromises()
    expect(wrapper.find('[data-testid="project-drawer"]').exists()).toBe(true)
    expect(wrapper.get('[data-tab="members"]').attributes('class')).toContain('project-drawer__tab--active')

    await wrapper.get('.app-drawer__close').trigger('click')
    dropdown.vm.$emit('command', 'settings')
    await flushPromises()
    expect(wrapper.get('[data-tab="settings"]').attributes('class')).toContain('project-drawer__tab--active')
  })

  it('does not load project workspaces before a project drawer is opened', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()

    expect(requestSpy.mock.calls.filter(([request]) => request.path === '/workspaces')).toHaveLength(0)

    const dropdown = wrapper.find('.project-card').findComponent({ name: 'ElDropdown' })
    dropdown.vm.$emit('command', 'workspaces')
    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces' && request.query?.projectId === 'project-nexum')).toBe(true))
  })

  it('filters archived projects into their own tab and restores them', async () => {
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()
    const store = useProjectStore()

    await store.archiveProject('project-template')
    await flushPromises()
    await vi.waitFor(() => expect(wrapper.get('[data-testid="project-filter-archived"]').text()).toContain('1'))

    expect(wrapper.get('[data-testid="project-filter-active"]').text()).toContain('2')
    expect(wrapper.get('[data-testid="project-filter-archived"]').text()).toContain('1')
    expect(wrapper.text()).not.toContain('研发模板实验室')

    await wrapper.get('[data-testid="project-filter-archived"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('研发模板实验室'))
    expect(wrapper.text()).toContain('已归档')

    await wrapper.get('[data-testid="project-restore-project-template"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[data-testid="project-filter-archived"]').text()).toContain('0'))
  })

  /**
   * 验证设置下拉菜单可以打开归档管理。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-06
   */
})
