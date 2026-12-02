import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import OrganizationPage from './OrganizationPage.vue'

describe('OrganizationPage', () => {
  it('shows the department tree, user list, and roles entry', () => {
    const wrapper = mount(OrganizationPage, {
      global: {
        plugins: [createPinia()],
      },
    })

    expect(wrapper.get('h1').text()).toBe('组织管理')
    expect(wrapper.text()).toContain('研发中心')
    expect(wrapper.text()).toContain('人员目录')
    expect(wrapper.text()).toContain('角色与权限')
  })
})
