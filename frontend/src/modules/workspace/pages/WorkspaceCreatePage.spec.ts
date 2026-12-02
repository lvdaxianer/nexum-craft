import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import WorkspaceCreatePage from './WorkspaceCreatePage.vue'

describe('WorkspaceCreatePage', () => {
  it('shows project selection and isolated workspace settings', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/workspaces/new', component: WorkspaceCreatePage }],
    })
    await router.push('/workspaces/new')
    await router.isReady()

    const wrapper = mount(WorkspaceCreatePage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    expect(wrapper.get('h1').text()).toBe('新建工作区')
    expect(wrapper.text()).toContain('所属项目')
    expect(wrapper.text()).toContain('物理隔离路径')
    expect(wrapper.text()).toContain('工作区标签')
  })
})
