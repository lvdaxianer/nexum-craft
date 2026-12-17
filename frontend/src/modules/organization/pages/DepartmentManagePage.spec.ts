import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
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
    await vi.waitFor(() => expect(wrapper.text()).toContain('研发中心'))

    expect(wrapper.get('h1').text()).toBe('组织管理')
    expect(wrapper.text()).toContain('部门架构')
    expect(wrapper.text()).toContain('研发中心')
  })

  it('renders nested departments and filters the tree by keyword', async () => {
    const wrapper = mount(DepartmentManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('支付小组'))

    await wrapper.get('[data-testid="department-search"]').setValue('产品')
    await vi.waitFor(() => {
      expect(wrapper.get('.el-tree-node[data-key="dept-rd"]').classes()).toContain('is-hidden')
      expect(wrapper.get('.el-tree-node[data-key="dept-product"]').classes()).not.toContain('is-hidden')
    })
  })

  it('validates department form inline without native select elements', async () => {
    const wrapper = mount(DepartmentManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('研发中心'))

    await wrapper.get('[data-testid="department-create"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('.el-drawer').exists()).toBe(true))
    expect(wrapper.find('.el-drawer select').exists()).toBe(false)

    await wrapper.get('#department-edit-form').trigger('submit')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入部门名称'))
  })
})
