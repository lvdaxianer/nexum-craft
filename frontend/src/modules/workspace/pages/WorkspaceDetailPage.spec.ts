import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it } from 'vitest'
import WorkspaceDetailPage from './WorkspaceDetailPage.vue'

describe('WorkspaceDetailPage', () => {
  beforeEach(() => {
    window.localStorage.removeItem('nexum-craft.workspace-material.workspace-main')
  })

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
    expect(wrapper.text()).toContain('转换需求文档')

    await wrapper.get('.danger-zone__action').trigger('click')
    expect(wrapper.text()).toContain('确认删除工作区？')
  })

  it('locks the first uploaded material and opens the requirement conversation', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/workspaces/:id', component: WorkspaceDetailPage },
        { path: '/workspaces/:id/delivery', component: { template: '<div>delivery</div>' } },
      ],
    })
    await router.push('/workspaces/workspace-main')
    await router.isReady()

    const wrapper = mount(WorkspaceDetailPage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })
    const file = new File(['需求内容'], '支付平台需求说明.md', { type: 'text/markdown' })

    expect(wrapper.get('[data-testid="convert-requirement"]').attributes('disabled')).toBeDefined()
    const uploadInput = wrapper.get('[data-testid="material-upload"]')
    Object.defineProperty(uploadInput.element, 'files', { configurable: true, value: [file] })
    await uploadInput.trigger('change')

    expect(wrapper.text()).toContain('支付平台需求说明.md')
    expect(wrapper.find('[data-testid="material-upload"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="convert-requirement"]').attributes('disabled')).toBeUndefined()

    await wrapper.get('[data-testid="convert-requirement"]').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toContain('/workspaces/workspace-main/delivery')
    expect(router.currentRoute.value.fullPath).toContain('material=')
  })
})
