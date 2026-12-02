import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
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
})
