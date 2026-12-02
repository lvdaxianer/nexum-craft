import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import DepartmentManagePage from './DepartmentManagePage.vue'

describe('DepartmentManagePage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('shows the department tree', async () => {
    const wrapper = mount(DepartmentManagePage, {
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    expect(wrapper.get('h1').text()).toBe('组织管理')
    expect(wrapper.text()).toContain('部门架构')
    expect(wrapper.text()).toContain('研发中心')
  })
})
