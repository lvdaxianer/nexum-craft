import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import CodingWorkbenchPage from './CodingWorkbenchPage.vue'

describe('CodingWorkbenchPage', () => {
  it('shows the five coding areas and opens a file from the tree', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/workspaces/:id/coding', component: CodingWorkbenchPage }],
    })
    await router.push('/workspaces/workspace-main/coding')
    await router.isReady()

    const wrapper = mount(CodingWorkbenchPage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    expect(wrapper.get('h1').text()).toBe('Coding 工作台')
    expect(wrapper.text()).toContain('文件树')
    expect(wrapper.text()).toContain('Agent')
    expect(wrapper.text()).toContain('终端')
    expect(wrapper.text()).toContain('变更预览')
    expect(wrapper.find('[data-file-id="file-app"]').exists()).toBe(true)

    await wrapper.get('[data-file-id="file-app"]').trigger('click')

    expect(wrapper.get('textarea').element.value).toContain('NexumCraftApp')
  })

  it('uses the mobile panel switcher to expose one workbench area at a time', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/workspaces/:id/coding', component: CodingWorkbenchPage }],
    })
    await router.push('/workspaces/workspace-main/coding')
    await router.isReady()

    const wrapper = mount(CodingWorkbenchPage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    await wrapper.get('[data-panel-tab="agent"]').trigger('click')

    expect(wrapper.get('[data-active-panel]').attributes('data-active-panel')).toBe('agent')
    expect(wrapper.get('[data-panel-tab="agent"]').attributes('aria-selected')).toBe('true')
  })
})
