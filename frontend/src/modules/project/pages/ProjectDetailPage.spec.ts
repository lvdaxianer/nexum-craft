import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import ProjectDetailPage from './ProjectDetailPage.vue'

describe('ProjectDetailPage', () => {
  it('shows the project source and workspace entry point', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/projects/:id', component: ProjectDetailPage }],
    })
    await router.push('/projects/project-nexum')
    await router.isReady()

    const wrapper = mount(ProjectDetailPage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.get('h1').text()).toBe('Nexum Craft 平台')
    expect(wrapper.text()).toContain('Git 仓库')
    expect(wrapper.text()).toContain('工作区')
  })
})
