import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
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
    await vi.waitFor(() => expect(wrapper.text()).toContain('刷新目录'))

    expect(wrapper.get('h1').text()).toBe('角色管理')
    expect(wrapper.text()).toContain('角色与权限')
    expect(wrapper.text()).toContain('平台管理员')
    expect(wrapper.get('.el-table__header').text()).toContain('作用域')
    expect(wrapper.findAll('.el-table__body .el-table__row')).toHaveLength(1)
    expect(wrapper.text()).not.toContain('开发者')
  })

  it('uses the permission tree and validates role code and name', async () => {
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    await wrapper.get('.page-heading__action').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('.el-drawer').exists()).toBe(true))

    expect(wrapper.find('.el-drawer select').exists()).toBe(false)
    expect(wrapper.get('[data-testid="role-permission-selector"]')).toBeTruthy()
    expect(wrapper.get('[data-testid="role-permission-tree"]')).toBeTruthy()
    expect(wrapper.text()).toContain('菜单权限')
    expect(wrapper.text()).toContain('功能权限')
    await wrapper.get('#role-edit-form').trigger('submit')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入角色编码'))
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入角色名称'))
  })

  it('saves only leaf permission ids after creating a role', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    await wrapper.get('.page-heading__action').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="role-permission-tree"]').exists()).toBe(true))

    await wrapper.get('input[placeholder="例如 project-admin"]').setValue('menu-reviewer')
    await wrapper.get('input[placeholder="请输入角色名称"]').setValue('菜单审阅员')
    const selector = wrapper.getComponent({ name: 'RolePermissionSelector' })
    selector.getComponent({ name: 'ElTree' }).vm.setCheckedKeys(['permission-menu-projects'])
    await selector.findAll('[data-testid="role-action-permissions"] .el-checkbox__original')[1].setValue(true)

    await wrapper.get('.el-drawer__footer .el-button--primary').trigger('click')
    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.method === 'PUT' && request.path.startsWith('/admin/roles/') && request.path.endsWith('/permissions'))).toBe(true))

    const permissionRequest = requestSpy.mock.calls.find(([request]) => request.method === 'PUT' && request.path.endsWith('/permissions'))?.[0]
    expect(permissionRequest?.body).toEqual({ permissionIds: ['permission-menu-projects', 'permission-project-read'] })
    expect(permissionRequest?.body).not.toEqual(expect.objectContaining({ permissionIds: expect.arrayContaining(['menu-group:platform']) }))
  })

  it('keeps the built-in platform admin role read-only', async () => {
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    await wrapper.get('[aria-label="配置平台管理员"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('内置超级管理员角色受保护'))

    expect(wrapper.get('.el-drawer__footer .el-button--primary').attributes('disabled')).toBeDefined()
  })

  it('keeps the drawer open and exposes an error when saving fails', async () => {
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    await wrapper.get('.page-heading__action').trigger('click')
    await wrapper.get('input[placeholder="例如 project-admin"]').setValue('failed-role')
    await wrapper.get('input[placeholder="请输入角色名称"]').setValue('保存失败角色')
    mockApiControl.failNext('/admin/roles', new ApiError(503, 'ROLE_SAVE_FAILED', '角色保存失败'))

    await wrapper.get('.el-drawer__footer .el-button--primary').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('角色保存失败'))

    expect(wrapper.find('.el-drawer').exists()).toBe(true)
  })

  it('disables repeated saves while the first role command is pending', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    mockApiControl.setDelay(40)
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    await vi.waitFor(() => expect(wrapper.text()).toContain('刷新目录'))
    await wrapper.get('.page-heading__action').trigger('click')
    await wrapper.get('input[placeholder="例如 project-admin"]').setValue('delayed-role')
    await wrapper.get('input[placeholder="请输入角色名称"]').setValue('延迟角色')
    const saveButton = wrapper.get('.el-drawer__footer .el-button--primary')

    await saveButton.trigger('click')
    await vi.waitFor(() => expect(saveButton.attributes('disabled')).toBeDefined())
    await saveButton.trigger('click')
    await vi.waitFor(() => expect(requestSpy.mock.calls.filter(([request]) => request.method === 'POST' && request.path === '/admin/roles')).toHaveLength(1), { timeout: 3000 })

    expect(requestSpy.mock.calls.filter(([request]) => request.method === 'POST' && request.path === '/admin/roles')).toHaveLength(1)
  })
})
