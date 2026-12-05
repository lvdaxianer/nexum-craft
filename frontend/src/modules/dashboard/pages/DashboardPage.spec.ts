import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useDashboardStore } from '../stores/dashboard.store'
import DashboardPage from './DashboardPage.vue'

describe('DashboardPage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('shows the workspace overview and recent projects', () => {
    const wrapper = mount(DashboardPage, {
      global: {
        plugins: [createPinia()],
        stubs: {
          RouterLink: true,
        },
      },
    })

    expect(wrapper.get('h1').text()).toBe('工作台')
    expect(wrapper.text()).toContain('最近项目')
    expect(wrapper.text()).toContain('运行中的任务')
  })

  it('keeps recent project content visible while refreshing the dashboard', async () => {
    const wrapper = mount(DashboardPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()
    const firstProject = wrapper.find('.project-row').element
    mockApiControl.setDelay(40)

    await wrapper.get('[data-testid="dashboard-refresh"]').trigger('click')

    expect(wrapper.find('.project-row').element).toBe(firstProject)
    expect(wrapper.get('[data-testid="dashboard-refresh"]').text()).toContain('刷新中')
    await flushPromises()
  })

  it('points the quick start at project creation when no project exists', async () => {
    const wrapper = mount(DashboardPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await new Promise((resolve) => setTimeout(resolve, 10))
    const dashboardStore = useDashboardStore()

    dashboardStore.projectsState = []
    await wrapper.vm.$nextTick()

    expect(wrapper.text()).toContain('先创建项目')
    expect(wrapper.get('.quick-start__link').attributes('to')).toBe('/projects/new')
  })
})
