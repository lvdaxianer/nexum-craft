import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import ProjectDetailPage from './ProjectDetailPage.vue'

describe('ProjectDetailPage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('shows the project source and workspace entry point', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/projects/:id', component: ProjectDetailPage }],
    })
    await router.push('/projects/project-nexum')
    await router.isReady()

    const wrapper = mount(ProjectDetailPage, {
      global: { plugins: [createPinia(), router] },
    })

    expect(wrapper.get('h1').text()).toBe('Nexum Craft 平台')
    expect(wrapper.text()).toContain('Git 仓库')
    expect(wrapper.text()).toContain('工作区')
    expect(wrapper.findAll('a').some((link) => link.attributes('href') === '/projects/project-nexum/materials')).toBe(true)
  })

  it('loads only the current project workspaces', async () => {
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/projects/:id', component: ProjectDetailPage }],
    })
    await router.push('/projects/project-nexum')
    await router.isReady()

    mount(ProjectDetailPage, {
      global: { plugins: [createPinia(), router], stubs: { RouterLink: true } },
    })

    await vi.waitFor(() => expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces' && request.query?.projectId === 'project-nexum')).toBe(true))
    expect(requestSpy.mock.calls.some(([request]) => request.path === '/workspaces' && !request.query?.projectId)).toBe(false)
  })
})
