import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { useProjectStore } from './project.store'

describe('project store api lifecycle', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps the existing list visible while a refresh is pending', async () => {
    const store = useProjectStore()
    const firstProjectId = store.projectState[0].id
    mockApiControl.setDelay(40)

    const refresh = store.loadProjects()

    expect(store.isRefreshing).toBe(true)
    expect(store.projectState[0].id).toBe(firstProjectId)
    await refresh
    expect(store.isRefreshing).toBe(false)
  })

  it('preserves data and exposes retryable error state when refresh fails', async () => {
    const store = useProjectStore()
    const firstProjectId = store.projectState[0].id
    mockApiControl.failNext('/projects', new ApiError(503, 'MOCK_UNAVAILABLE', '项目服务暂不可用'))

    await expect(store.loadProjects()).resolves.toBe(false)
    expect(store.projectState[0].id).toBe(firstProjectId)
    expect(store.errorMessage).toContain('项目服务暂不可用')

    await expect(store.loadProjects()).resolves.toBe(true)
    expect(store.errorMessage).toBe('')
  })

  it('creates a project with both selected model ids', async () => {
    const store = useProjectStore()

    const project = await store.createProject({
      name: '双模型项目',
      description: '项目创建契约',
      type: 'blank',
      source: '空白目录',
      textModelId: 'model-nexum',
      multimodalModelId: 'model-local',
    })

    expect(project.textModelId).toBe('model-nexum')
    expect(project.multimodalModelId).toBe('model-local')
  })

  it('updates project metadata and synchronizes the matching list and detail records', async () => {
    const store = useProjectStore()
    await store.loadProjectDetail('project-nexum')
    const requestSpy = vi.spyOn(mockApiTransport, 'request')

    const updated = await store.updateProject('project-nexum', {
      name: '更新后的项目名称',
      description: '更新后的项目描述',
    })

    expect(updated).toMatchObject({ name: '更新后的项目名称', description: '更新后的项目描述' })
    expect(store.projectState.find((project) => project.id === 'project-nexum')).toMatchObject({
      name: '更新后的项目名称',
      description: '更新后的项目描述',
    })
    expect(store.getProjectDetailState('project-nexum').project).toMatchObject({
      name: '更新后的项目名称',
      description: '更新后的项目描述',
    })
    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'PUT',
      path: '/projects/project-nexum',
      body: expect.objectContaining({
        scenario: 'delivery',
        type: 'git',
        source: 'github.com/lvdaxianer/nexum-craft',
        textModelId: 'model-nexum',
        multimodalModelId: 'model-local',
      }),
    }))
  })

  it('loads project detail by id and exposes retryable scoped state', async () => {
    const store = useProjectStore()
    const project = await store.loadProjectDetail('project-nexum')

    expect(project?.id).toBe('project-nexum')
    expect(store.getProjectDetailState('project-nexum')).toMatchObject({ loading: false, error: '' })

    mockApiControl.failNext('/projects/project-nexum', new ApiError(503, 'PROJECT_UNAVAILABLE', '项目详情暂不可用'))
    await expect(store.loadProjectDetail('project-nexum')).resolves.toBeUndefined()
    expect(store.getProjectDetailState('project-nexum').error).toContain('项目详情暂不可用')

    await expect(store.loadProjectDetail('project-nexum')).resolves.toMatchObject({ id: 'project-nexum' })
    expect(store.getProjectDetailState('project-nexum').error).toBe('')
  })

  it('removes a deleted project from the list and clears its detail cache', async () => {
    const store = useProjectStore()
    await expect(store.loadProjectDetail('project-nexum')).resolves.toMatchObject({ id: 'project-nexum' })
    await store.archiveProject('project-nexum')

    await expect(store.deleteProject('project-nexum')).resolves.toBeUndefined()

    expect(store.projectState.some((project) => project.id === 'project-nexum')).toBe(false)
    expect(store.getProjectDetailState('project-nexum').project).toBeUndefined()
    expect(store.getProjectById('project-nexum')).toBeUndefined()
  })
})
