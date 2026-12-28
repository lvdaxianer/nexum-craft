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

  it('does not let an older page response overwrite the latest query', async () => {
    const store = useProjectStore()
    let resolveFirst!: (value: unknown) => void
    const firstPage = new Promise<unknown>((resolve) => { resolveFirst = resolve })
    const requestSpy = vi.spyOn(mockApiTransport, 'request').mockImplementation((request) => {
      if (request.query?.page === 1) return firstPage
      return Promise.resolve({
        items: [store.projectState[0]],
        page: 2,
        pageSize: 10,
        total: 11,
        totalPages: 2,
      })
    })

    const first = store.loadProjects({ page: 1, pageSize: 10, archived: false })
    const second = store.loadProjects({ page: 2, pageSize: 10, archived: false })
    await expect(second).resolves.toBe(true)
    resolveFirst({
      items: [store.projectState[0]],
      page: 1,
      pageSize: 10,
      total: 11,
      totalPages: 2,
    })

    await expect(first).resolves.toBe(false)
    expect(store.projectPage.page).toBe(2)
    requestSpy.mockRestore()
  })

  it('keeps cards when the independent summary request fails and can retry it', async () => {
    const store = useProjectStore()
    await expect(store.loadProjects()).resolves.toBe(true)
    const firstProjectId = store.projectState[0].id
    mockApiControl.failNext('/projects/summary', new ApiError(503, 'SUMMARY_UNAVAILABLE', '项目汇总暂不可用'))

    await expect(store.loadProjectSummary()).resolves.toBe(false)

    expect(store.projectState[0].id).toBe(firstProjectId)
    expect(store.summaryErrorMessage).toContain('项目汇总暂不可用')
    await expect(store.loadProjectSummary()).resolves.toBe(true)
    expect(store.summaryErrorMessage).toBe('')
    expect(store.activeTotal).toBe(3)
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
      method: 'PATCH',
      path: '/projects/project-nexum/metadata',
      body: {
        name: '更新后的项目名称',
        description: '更新后的项目描述',
      },
    }))
  })

  it('updates the complete Git repository configuration and merges the server response', async () => {
    const store = useProjectStore()
    await store.loadProjectDetail('project-nexum')

    const updated = await store.updateProjectRepositories('project-nexum', [
      { source: 'https://git.example.com/team/web.git', branch: 'main', purpose: '前端' },
      { source: 'https://git.example.com/team/api.git', branch: 'develop', purpose: '后端' },
    ])

    expect(updated.repositories).toEqual([
      expect.objectContaining({ source: 'https://git.example.com/team/web.git', branch: 'main' }),
      expect.objectContaining({ source: 'https://git.example.com/team/api.git', branch: 'develop' }),
    ])
    expect(store.getProjectById('project-nexum')?.repositories).toHaveLength(2)

    const removed = await store.updateProjectRepositories('project-nexum', [
      { source: 'https://git.example.com/team/api.git', branch: 'develop', purpose: '后端' },
    ])
    expect(removed.repositories).toHaveLength(1)
    expect(removed.repositories?.[0].source).toBe('https://git.example.com/team/api.git')
  })

  it('preserves the current project when repository update fails', async () => {
    const store = useProjectStore()
    await store.loadProjectDetail('project-nexum')
    const current = store.getProjectById('project-nexum')
    mockApiControl.failNext('/projects/project-nexum', new ApiError(409, 'PROJECT_REPOSITORY_CONFLICT', '仓库目录重复'))

    await expect(store.updateProjectRepositories('project-nexum', [
      { source: 'https://git.example.com/team/web.git', branch: 'main' },
    ])).rejects.toThrow('仓库目录重复')
    expect(store.getProjectById('project-nexum')).toEqual(current)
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

  it('loads lightweight project options only when explicitly requested', async () => {
    const store = useProjectStore()
    const requestSpy = vi.spyOn(mockApiTransport, 'request')

    expect(store.projectOptions).toEqual([])
    expect(requestSpy.mock.calls.some(([request]) => request.path === '/projects/options')).toBe(false)

    await expect(store.loadProjectOptions()).resolves.toBe(true)

    expect(store.projectOptions).toHaveLength(3)
    expect(store.projectOptions[0]).toMatchObject({ id: expect.any(String), name: expect.any(String), archived: false })
    expect(requestSpy.mock.calls.filter(([request]) => request.path === '/projects/options')).toHaveLength(1)

    await store.loadProjectOptions()
    expect(requestSpy.mock.calls.filter(([request]) => request.path === '/projects/options')).toHaveLength(1)
  })

  it('keeps project options error local and retries the options request', async () => {
    const store = useProjectStore()
    mockApiControl.failNext('/projects/options', new ApiError(503, 'OPTIONS_UNAVAILABLE', '项目选项暂不可用'))

    await expect(store.loadProjectOptions()).resolves.toBe(false)
    expect(store.projectOptionsError).toContain('项目选项暂不可用')
    expect(store.errorMessage).toBe('')

    await expect(store.loadProjectOptions()).resolves.toBe(true)
    expect(store.projectOptionsError).toBe('')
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
