import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import WorkspaceDetailPage from './WorkspaceDetailPage.vue'

describe('WorkspaceDetailPage', () => {
  it('shows the workspace path, branch, and coding entry point', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/workspaces/:id', component: WorkspaceDetailPage }],
    })
    await router.push('/workspaces/workspace-main')
    await router.isReady()

    const wrapper = mount(WorkspaceDetailPage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    expect(wrapper.get('h1').text()).toBe('主线开发')
    expect(wrapper.text()).toContain('/data/nexum/projects/nexum/workspaces/main')
    expect(wrapper.text()).toContain('进入 Coding 工作台')
    expect(wrapper.text()).toContain('工作区快照')

    await wrapper.get('.danger-zone__action').trigger('click')
    expect(wrapper.text()).toContain('确认删除工作区？')
  })
})
