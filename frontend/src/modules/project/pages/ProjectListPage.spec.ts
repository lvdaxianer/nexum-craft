import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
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
    expect(wrapper.findAll('.project-card')).toHaveLength(1)
    expect(wrapper.text()).toContain('Nexum Craft 平台')
    expect(wrapper.text()).not.toContain('支付流程探索')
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
    await flushPromises()

    expect(routerReplace).toHaveBeenLastCalledWith({ query: { source: 'keep', like: 'payment' } })
    expect(wrapper.get('.list-empty').text()).toContain('没有匹配的项目')
    expect(wrapper.text()).not.toContain('支付流程探索')

    await wrapper.get('[data-testid="project-keyword-clear"]').trigger('click')
    await flushPromises()

    expect(routerReplace).toHaveBeenLastCalledWith({ query: { source: 'keep', like: undefined } })
    expect(wrapper.findAll('.project-card')).toHaveLength(3)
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

    expect(wrapper.findAll('.project-card')).toHaveLength(1)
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

    const dropdown = wrapper.findAllComponents({ name: 'ElDropdown' })[1]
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

    const dropdown = wrapper.findAllComponents({ name: 'ElDropdown' })[1]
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
    expect(wrapper.text()).toContain('研发模板实验室')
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
  it('opens archive management from the settings dropdown', async () => {
    const wrapper = mount(ProjectListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()

    await wrapper.get('[data-testid="project-settings-trigger"]').trigger('click')
    await flushPromises()

    expect(document.body.textContent).toContain('归档管理')
    const archiveItem = Array.from(document.body.querySelectorAll('.el-dropdown-menu__item'))
      .find((item) => item.textContent?.includes('归档管理'))
    expect(archiveItem).toBeTruthy()
    wrapper.findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'archive-management')
    await flushPromises()

    expect(wrapper.get('[data-testid="project-filter-archived"]').attributes('class')).toContain('project-filter__item--on')
  })
})
