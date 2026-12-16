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
})
