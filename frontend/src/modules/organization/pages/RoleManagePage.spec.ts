import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import RoleManagePage from './RoleManagePage.vue'

describe('RoleManagePage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('shows the role and permission panel', async () => {
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))

    expect(wrapper.get('h1').text()).toBe('角色管理')
    expect(wrapper.text()).toContain('角色与权限')
    expect(wrapper.text()).toContain('平台管理员')
    expect(wrapper.get('.el-table__header').text()).toContain('作用域')
    expect(wrapper.findAll('.el-table__body .el-table__row')).toHaveLength(4)
  })

  it('uses Element Plus form controls and validates role code and name', async () => {
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    await wrapper.get('.page-heading__action').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('.el-drawer').exists()).toBe(true))

    expect(wrapper.find('.el-drawer select').exists()).toBe(false)
    expect(wrapper.findAllComponents({ name: 'ElSelect' }).length).toBeGreaterThan(0)
    await wrapper.get('#role-edit-form').trigger('submit')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入角色编码'))
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入角色名称'))
  })
})
