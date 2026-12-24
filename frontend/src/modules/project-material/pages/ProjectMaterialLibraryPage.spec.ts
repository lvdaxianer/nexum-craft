import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import ProjectMaterialLibraryPage from './ProjectMaterialLibraryPage.vue'

describe('ProjectMaterialLibraryPage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('renders the project-scoped list and split editor preview', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/projects/:id/materials', component: ProjectMaterialLibraryPage }] })
    await router.push('/projects/project-nexum/materials')
    await router.isReady()
    const wrapper = mount(ProjectMaterialLibraryPage, { global: { plugins: [createPinia(), router] } })

    await vi.waitFor(() => expect(wrapper.text()).toContain('项目上下文说明'))
    expect(wrapper.text()).toContain('项目资料库')
    expect(wrapper.text()).toContain('项目上下文说明')
    expect(wrapper.find('[aria-label="Markdown 正文"]').exists()).toBe(true)
    expect(wrapper.find('.preview-pane').exists()).toBe(true)
  })
})
