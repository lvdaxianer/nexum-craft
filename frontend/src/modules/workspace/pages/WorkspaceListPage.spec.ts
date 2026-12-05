import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import { mockApiControl } from '@/api/mock-api'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { useWorkspaceStore } from '../stores/workspace.store'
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

  it('groups workspaces by project', () => {
    const wrapper = mount(WorkspaceListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    const groups = wrapper.findAll('.workspace-group')
    expect(groups).toHaveLength(3)
    expect(groups[0].get('h2').text()).toBe('Nexum Craft 平台')
    expect(groups[0].text()).toContain('3 个工作区')
    expect(groups[1].get('h2').text()).toBe('支付流程探索')
    expect(groups[2].get('h2').text()).toBe('研发模板实验室')
  })

  it('shows an empty state instead of a blank page when there are no workspaces', async () => {
    mockApiControl.setDelay(0)
    const wrapper = mount(WorkspaceListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await new Promise((resolve) => setTimeout(resolve, 10))
    const store = useWorkspaceStore()

    store.workspaceState = []
    await wrapper.vm.$nextTick()

    expect(wrapper.find('.list-empty').exists()).toBe(true)
    expect(wrapper.text()).toContain('暂无工作区')
  })

  it('guides to create a project first when no project exists', async () => {
    mockApiControl.setDelay(0)
    const wrapper = mount(WorkspaceListPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await new Promise((resolve) => setTimeout(resolve, 10))
    const workspaceStore = useWorkspaceStore()
    const projectStore = useProjectStore()

    workspaceStore.workspaceState = []
    projectStore.projectState = []
    await wrapper.vm.$nextTick()

    expect(wrapper.text()).toContain('还没有项目')
    expect(wrapper.text()).toContain('工作区必须归属于项目')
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
