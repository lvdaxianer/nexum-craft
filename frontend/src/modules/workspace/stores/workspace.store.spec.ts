import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useWorkspaceStore, type WorkspaceTaskStatus } from './workspace.store'

describe('workspace long task lifecycle', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps the five long task states visible in workspace data', () => {
    const store = useWorkspaceStore()
    const statuses = store.workspaceState.map((workspace) => workspace.agentTask?.status).filter(Boolean) as WorkspaceTaskStatus[]

    expect(new Set(statuses)).toEqual(new Set(['queued', 'processing', 'completed', 'failed', 'cancelled']))
  })

  it('cancels a task once and retries failed or cancelled tasks through the API', async () => {
    const store = useWorkspaceStore()
    mockApiControl.setDelay(40)

    const firstCancel = store.cancelTask('workspace-auth')
    const duplicateCancel = store.cancelTask('workspace-auth')

    expect(store.isTaskPending('workspace-auth')).toBe(true)
    await expect(firstCancel).resolves.toBe(true)
    await expect(duplicateCancel).resolves.toBe(false)
    expect(store.getWorkspaceById('workspace-auth')?.agentTask?.status).toBe('cancelled')

    await expect(store.retryTask('workspace-auth')).resolves.toBe(true)
    expect(store.getWorkspaceById('workspace-auth')?.agentTask?.status).toBe('queued')
  })

  it('keeps workspace data and exposes a retryable list error', async () => {
    const store = useWorkspaceStore()
    const firstWorkspaceId = store.workspaceState[0].id
    mockApiControl.failNext('/workspaces', new ApiError(503, 'WORKSPACE_UNAVAILABLE', '工作区服务暂不可用'))

    await expect(store.loadWorkspaces()).resolves.toBe(false)
    expect(store.workspaceState[0].id).toBe(firstWorkspaceId)
    expect(store.errorMessage).toContain('工作区服务暂不可用')

    await expect(store.loadWorkspaces()).resolves.toBe(true)
    expect(store.errorMessage).toBe('')
  })

  it('keeps the previous snapshot list when loading fails and retries successfully', async () => {
    const store = useWorkspaceStore()
    const workspaceId = 'workspace-main'
    const initialSnapshotCount = store.getSnapshots(workspaceId).length
    mockApiControl.failNext(`/workspaces/${workspaceId}/snapshots`, new ApiError(503, 'SNAPSHOT_UNAVAILABLE', '快照服务暂不可用'))

    await expect(store.loadSnapshots(workspaceId)).resolves.toEqual([])
    expect(store.getSnapshots(workspaceId)).toHaveLength(initialSnapshotCount)
    expect(store.errorMessage).toContain('快照服务暂不可用')

    await expect(store.loadSnapshots(workspaceId)).resolves.toHaveLength(initialSnapshotCount)
    expect(store.errorMessage).toBe('')
  })

  it('loads project workspaces and one workspace detail through scoped states', async () => {
    const store = useWorkspaceStore()

    await expect(store.loadWorkspacesByProject('project-nexum')).resolves.toHaveLength(3)
    expect(store.getProjectWorkspaceState('project-nexum')).toMatchObject({ loading: false, error: '' })

    await expect(store.loadWorkspaceDetail('workspace-main')).resolves.toMatchObject({ id: 'workspace-main' })
    expect(store.getWorkspaceDetailState('workspace-main')).toMatchObject({ loading: false, error: '' })
  })

  it('does not expose a failed scoped request as successful data', async () => {
    const store = useWorkspaceStore()
    mockApiControl.failNext('/workspaces/workspace-main', new ApiError(503, 'WORKSPACE_DETAIL_UNAVAILABLE', '工作区详情暂不可用'))

    await expect(store.loadWorkspaceDetail('workspace-main')).resolves.toBeUndefined()
    expect(store.getWorkspaceDetailState('workspace-main').error).toContain('工作区详情暂不可用')

    await expect(store.loadWorkspaceDetail('workspace-main')).resolves.toMatchObject({ id: 'workspace-main' })
    expect(store.getWorkspaceDetailState('workspace-main').error).toBe('')
  })

  it('merges a renamed workspace by id and clears a previous error', async () => {
    const store = useWorkspaceStore()

    await expect(store.renameWorkspace('workspace-main', '重命名后的工作区')).resolves.toMatchObject({
      id: 'workspace-main',
      name: '重命名后的工作区',
    })
    expect(store.getWorkspaceById('workspace-main')?.name).toBe('重命名后的工作区')
    expect(store.getWorkspaceById('workspace-auth')?.name).not.toBe('重命名后的工作区')
    expect(store.errorMessage).toBe('')
  })

  it('keeps the workspace name unchanged and exposes a retryable rename error', async () => {
    const store = useWorkspaceStore()
    mockApiControl.failNext('/workspaces/workspace-main/name', new ApiError(409, 'CONFLICT', '工作区名称已存在'))

    await expect(store.renameWorkspace('workspace-main', '重复名称')).rejects.toThrow('工作区名称已存在')
    expect(store.getWorkspaceById('workspace-main')?.name).toBe('主线开发')
    expect(store.errorMessage).toContain('工作区名称已存在')
  })
})
