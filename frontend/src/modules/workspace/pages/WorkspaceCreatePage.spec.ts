import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useProjectStore } from '@/modules/project/stores/project.store'
import WorkspaceCreatePage from './WorkspaceCreatePage.vue'

async function mountPage() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/workspaces/new', component: WorkspaceCreatePage }],
  })
  await router.push('/workspaces/new')
  await router.isReady()

  return mount(WorkspaceCreatePage, {
    global: {
      plugins: [createPinia(), router],
      stubs: { RouterLink: { template: '<a><slot /></a>' } },
    },
  })
}

describe('WorkspaceCreatePage', () => {
  it('shows project selection and isolated workspace settings', async () => {
    const wrapper = await mountPage()

    expect(wrapper.get('h1').text()).toBe('新建工作区')
    expect(wrapper.text()).toContain('所属项目')
    expect(wrapper.text()).toContain('物理隔离路径')
    expect(wrapper.text()).toContain('工作区标签')
  })

  it('guides to create a project first when no project exists', async () => {
    resetMockApi()
    mockApiControl.setDelay(0)
    const wrapper = await mountPage()
    await new Promise((resolve) => setTimeout(resolve, 10))
    const projectStore = useProjectStore()

    projectStore.projectState = []
    await wrapper.vm.$nextTick()

    expect(wrapper.text()).toContain('还没有可选择的项目')
    expect(wrapper.text()).toContain('工作区必须归属于项目')
    expect(wrapper.find('form').exists()).toBe(false)
  })
})
