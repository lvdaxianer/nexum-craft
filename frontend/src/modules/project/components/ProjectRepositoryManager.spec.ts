import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { ApiError } from '@/api/client'
import { useProjectStore } from '../stores/project.store'
import ProjectRepositoryManager from './ProjectRepositoryManager.vue'

const routerPush = vi.fn()
vi.mock('vue-router', () => ({ useRouter: () => ({ push: routerPush }) }))

describe('ProjectRepositoryManager', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    window.sessionStorage.clear()
    routerPush.mockReset()
  })

  it('adds a repository and persists the complete list', async () => {
    const pinia = createPinia()
    const store = useProjectStore(pinia)
    await store.loadProjectDetail('project-nexum')
    const wrapper = mount(ProjectRepositoryManager, {
      props: { projectId: 'project-nexum' },
      global: { plugins: [pinia] },
    })

    await wrapper.get('[data-testid="repository-add"]').trigger('click')
    await wrapper.get('[data-testid="repository-source-input"]').setValue('https://git.example.com/team/api.git')
    await wrapper.get('[data-testid="repository-branch-input"]').setValue('develop')
    await wrapper.get('[data-testid="repository-purpose-input"]').setValue('接口服务')
    await wrapper.get('[data-testid="repository-save"]').trigger('click')
    await vi.waitFor(() => expect(store.getProjectById('project-nexum')?.repositories).toHaveLength(2))

    expect(store.getProjectById('project-nexum')?.repositories).toHaveLength(2)
    expect(store.getProjectById('project-nexum')?.repositories?.[1]).toMatchObject({
      source: 'https://git.example.com/team/api.git',
      branch: 'develop',
      purpose: '接口服务',
    })
    expect(wrapper.text()).toContain('让 AI 同步')
  })

  it('removes a repository only after the explicit confirmation', async () => {
    const pinia = createPinia()
    const store = useProjectStore(pinia)
    await store.loadProjectDetail('project-nexum')
    await store.updateProjectRepositories('project-nexum', [
      { source: 'https://git.example.com/team/frontend.git', branch: 'main', purpose: '前端' },
      { source: 'https://git.example.com/team/api.git', branch: 'main', purpose: '接口' },
    ])
    const wrapper = mount(ProjectRepositoryManager, { props: { projectId: 'project-nexum' }, global: { plugins: [pinia] } })

    await wrapper.get('[data-testid="repository-remove-1"]').trigger('click')
    expect(wrapper.find('[data-testid="repository-confirm-remove"]').exists()).toBe(true)
    await wrapper.get('[data-testid="repository-confirm-remove"]').trigger('click')
    await vi.waitFor(() => expect(store.getProjectById('project-nexum')?.repositories).toHaveLength(1))

    expect(store.getProjectById('project-nexum')?.repositories).toHaveLength(1)
  })

  it('keeps the draft visible when the server rejects an update', async () => {
    const pinia = createPinia()
    const store = useProjectStore(pinia)
    await store.loadProjectDetail('project-nexum')
    const wrapper = mount(ProjectRepositoryManager, { props: { projectId: 'project-nexum' }, global: { plugins: [pinia] } })

    await wrapper.get('[data-testid="repository-edit-0"]').trigger('click')
    await wrapper.get('[data-testid="repository-source-input"]').setValue('https://git.example.com/team/new.git')
    mockApiControl.failNext('/projects/project-nexum', new ApiError(503, 'TEMPORARY_ERROR', '服务暂不可用'))
    await wrapper.get('[data-testid="repository-save"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('服务暂不可用'))

    expect(wrapper.text()).toContain('服务暂不可用')
    expect(wrapper.get('[data-testid="repository-source-input"]').element).toHaveProperty('value', 'https://git.example.com/team/new.git')
    expect(store.getProjectById('project-nexum')?.repositories).toBeUndefined()
  })

  it('queues newly added repositories for an existing workspace', async () => {
    const pinia = createPinia()
    const store = useProjectStore(pinia)
    await store.loadProjectDetail('project-nexum')
    const workspaceStore = (await import('@/modules/workspace/stores/workspace.store')).useWorkspaceStore(pinia)
    await workspaceStore.loadWorkspacesByProject('project-nexum')
    const wrapper = mount(ProjectRepositoryManager, { props: { projectId: 'project-nexum' }, global: { plugins: [pinia] } })

    await wrapper.get('[data-testid="repository-add"]').trigger('click')
    await wrapper.get('[data-testid="repository-source-input"]').setValue('https://git.example.com/team/api.git')
    await wrapper.get('[data-testid="repository-save"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="repository-sync-panel"]').exists()).toBe(true))
    await wrapper.get('[data-testid="repository-sync-workspace-main"]').trigger('click')

    expect(window.sessionStorage.getItem('nexum.session.source-preparation.workspace-main')).toContain('team/api.git')
    expect(routerPush).toHaveBeenCalledWith('/workspaces/workspace-main/session')
  })
})
