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
  })
})
