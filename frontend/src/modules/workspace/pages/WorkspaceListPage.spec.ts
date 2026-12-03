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

  it('shows long task states and recovery actions in workspace cards', async () => {
    const wrapper = mount(WorkspaceListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.text()).toContain('排队中')
    expect(wrapper.text()).toContain('处理中')
    expect(wrapper.text()).toContain('已完成')
    expect(wrapper.text()).toContain('失败')
    expect(wrapper.text()).toContain('已取消')
    expect(wrapper.find('[data-action="task-cancel"]').exists()).toBe(true)
    expect(wrapper.find('[data-action="task-retry"]').exists()).toBe(true)

    await wrapper.get('[data-action="task-cancel"]').trigger('click')
    expect(wrapper.text()).toContain('确认取消任务？')
  })
})
