import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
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
})
