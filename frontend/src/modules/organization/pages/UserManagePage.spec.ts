import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import UserManagePage from './UserManagePage.vue'

const PERMISSION_WAIT_TIMEOUT_MS = 3000

describe('UserManagePage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('shows the user directory', async () => {
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.find('.user-row').exists()).toBe(true))

    expect(wrapper.get('h1').text()).toBe('人员管理')
    expect(wrapper.text()).toContain('人员目录')
    expect(wrapper.find('.user-row').exists()).toBe(true)
  })

  it('keeps the user row mounted while the directory refreshes', async () => {
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.find('.user-row').exists()).toBe(true))
    const firstRow = wrapper.find('.user-row').element
    mockApiControl.setDelay(40)

    await wrapper.get('[data-testid="organization-refresh"]').trigger('click')

    expect(wrapper.find('.user-row').element).toBe(firstRow)
    expect(wrapper.get('[data-testid="organization-refresh"]').text()).toContain('刷新中')
    await flushPromises()
  })

  it('shows a permission recovery path when the directory is forbidden', async () => {
    mockApiControl.failNext('/organization/users', new ApiError(403, 'FORBIDDEN', '当前账号没有组织目录权限'))
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })

    await flushPromises()
    await vi.waitFor(() => expect(wrapper.find('[data-testid="organization-permission"]').exists()).toBe(true), { timeout: PERMISSION_WAIT_TIMEOUT_MS })

    expect(wrapper.get('[data-testid="organization-permission"]').text()).toContain('没有组织目录权限')
    expect(wrapper.find('[data-testid="organization-retry"]').exists()).toBe(true)
  })

  it('renders a real table header and filters users by keyword', async () => {
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.find('.user-row').exists()).toBe(true))

    expect(wrapper.get('.el-table__header').text()).toContain('成员')
    expect(wrapper.get('.el-table__header').text()).toContain('状态')
    expect(wrapper.find('.el-table__body .el-select').exists()).toBe(false)
    expect(wrapper.get('.el-table__body .user-row').text()).toContain('平台管理员')

    await wrapper.get('[data-testid="user-search"]').setValue('不存在的成员')
    await vi.waitFor(() => expect(wrapper.find('.user-row').exists()).toBe(false))
    expect(wrapper.text()).toContain('没有匹配的成员')
  })

  it('shows only the built-in administrator initially and exposes edit/delete actions', async () => {
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.find('.user-row').exists()).toBe(true))

    expect(wrapper.get('.user-table__grid').text()).toContain('平台管理员')
    expect(wrapper.get('.user-table__grid').text()).not.toContain('开发者')
    expect(wrapper.find('[data-testid^="user-edit-"]').exists()).toBe(true)
    await wrapper.get('[data-testid^="user-actions-"]').trigger('click')
    await vi.waitFor(() => expect(document.querySelector('[data-testid^="user-delete-"]')).not.toBeNull())
  })

  it('uses Element Plus selects in the create-user drawer and validates required fields', async () => {
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })
    await wrapper.get('[data-testid="user-create"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('.el-drawer').exists()).toBe(true))

    expect(wrapper.find('.el-drawer select').exists()).toBe(false)
    await wrapper.get('#create-user-form').trigger('submit')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入登录名'))
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入初始密码'))
  })
})
