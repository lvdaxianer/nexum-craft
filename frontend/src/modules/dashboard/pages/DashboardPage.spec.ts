import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import DashboardPage from './DashboardPage.vue'

describe('DashboardPage', () => {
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
})
