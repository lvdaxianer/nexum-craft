import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import WorkspaceListPage from './WorkspaceListPage.vue'

describe('WorkspaceListPage', () => {
  it('shows workspace labels and clone actions', () => {
    const wrapper = mount(WorkspaceListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.get('h1').text()).toBe('工作区')
    expect(wrapper.text()).toContain('探索')
    expect(wrapper.get('button[data-action="clone"]').text()).toContain('克隆')
  })
})
