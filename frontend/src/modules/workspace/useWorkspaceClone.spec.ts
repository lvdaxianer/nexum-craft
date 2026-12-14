import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { resetMockApi } from '@/api/mock-api'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { useWorkspaceStore } from './stores/workspace.store'
import { useWorkspaceClone } from './useWorkspaceClone'

describe('useWorkspaceClone', () => {
  beforeEach(async () => {
    setActivePinia(createPinia())
    resetMockApi()
    const workspaceStore = useWorkspaceStore()
    const projectStore = useProjectStore()
    await Promise.all([workspaceStore.loadWorkspaces(), projectStore.loadProjects()])
  })

  it('loads branches and submits the selected branch for a Git source', async () => {
    const flow = useWorkspaceClone()

    await flow.open('workspace-main')

    expect(flow.dialogProjectType.value).toBe('git')
    expect(flow.branches.value).toContain('release/stable')

    const clone = await flow.confirm({ name: '分支副本', branch: 'release/stable' })

    expect(clone?.branch).toBe('release/stable')
    expect(flow.sourceId.value).toBeNull()
  })

  it('creates a workspace-only clone when the Git project has no source address', async () => {
    const projectStore = useProjectStore()
    projectStore.projectState = projectStore.projectState.map((project) => project.id === 'project-nexum' ? { ...project, source: '  ' } : project)
    const flow = useWorkspaceClone()

    await flow.open('workspace-main')

    expect(flow.dialogProjectType.value).toBe('folder')
    expect(flow.branches.value).toEqual([])
  })
})
