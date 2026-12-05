import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useProjectStore } from '../stores/project.store'
import ProjectListPage from './ProjectListPage.vue'

describe('ProjectListPage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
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

    await wrapper.get('.project-toolbar button').trigger('click')

    expect(wrapper.find('.project-card').element).toBe(firstCard)
    expect(wrapper.get('.project-toolbar button').text()).toBe('刷新中…')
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
})
