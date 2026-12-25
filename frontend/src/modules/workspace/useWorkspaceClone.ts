import { computed, shallowRef } from 'vue'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { saveSourcePreparation } from '@/modules/session/source-preparation'
import { listWorkspaceBranchesRequest } from './api'
import { resolveWorkspaceCloneContext, type WorkspaceCloneContext } from './clone-flow'
import { useWorkspaceStore, type WorkspaceRecord } from './stores/workspace.store'
import { translate } from '@/i18n'

export interface WorkspaceClonePayload {
  name: string
  branch?: string
}

const DEFAULT_CONTEXT: WorkspaceCloneContext = {
  mode: 'workspace',
  dialogProjectType: 'folder',
  source: '',
  branch: undefined,
  repositories: [],
}

/**
 * 复用工作区克隆入口的来源、分支和提交状态。
 * @returns 克隆流程状态和操作方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
export function useWorkspaceClone() {
  const workspaceStore = useWorkspaceStore()
  const projectStore = useProjectStore()
  const sourceId = shallowRef<string | null>(null)
  const isCloning = shallowRef(false)
  const branches = shallowRef<string[]>([])
  const currentBranch = shallowRef('')
  const branchesLoading = shallowRef(false)
  const branchError = shallowRef('')
  const cloneError = shallowRef('')
  let requestSerial = 0
  const source = computed(() => sourceId.value ? workspaceStore.getWorkspaceById(sourceId.value) : undefined)
  const context = computed(() => {
    const workspace = source.value
    const project = workspace ? projectStore.getProjectById(workspace.projectId) : undefined
    return workspace && project ? resolveWorkspaceCloneContext(workspace, project) : DEFAULT_CONTEXT
  })

  async function open(id: string): Promise<void> {
    const requestId = ++requestSerial
    sourceId.value = id
    resetState()
    const workspace = workspaceStore.getWorkspaceById(id)
    if (!workspace) return
    if (!projectStore.getProjectById(workspace.projectId)) await projectStore.loadProjectDetail(workspace.projectId)
    if (requestId !== requestSerial) return
    currentBranch.value = workspace.branch
    if (context.value.mode === 'git') await loadBranches(id, workspace.branch, requestId)
  }

  async function loadBranches(id: string, fallback: string, requestId = requestSerial): Promise<void> {
    branchesLoading.value = true
    try {
      const result = await listWorkspaceBranchesRequest(id)
      if (requestId !== requestSerial) return
      currentBranch.value = result.currentBranch || fallback
      branches.value = Array.from(new Set([currentBranch.value, ...result.branches].filter(Boolean)))
      branchError.value = result.available ? (result.warning || '') : (result.warning || translate('ws.branchUnavailable'))
    } catch (error) {
      if (requestId !== requestSerial) return
      branches.value = fallback ? [fallback] : []
      branchError.value = error instanceof Error ? error.message : translate('ws.branchLoadFailed')
    } finally {
      if (requestId === requestSerial) branchesLoading.value = false
    }
  }

  async function retryBranches(): Promise<void> {
    if (source.value && context.value.mode === 'git') await loadBranches(source.value.id, currentBranch.value)
  }

  async function confirm(payload: WorkspaceClonePayload): Promise<WorkspaceRecord | null> {
    if (!source.value || isCloning.value) return null
    isCloning.value = true
    cloneError.value = ''
    try {
      return await createClone(source.value, payload)
    } catch (error) {
      cloneError.value = error instanceof Error ? error.message : translate('ws.cloneFailed')
      throw error
    } finally {
      isCloning.value = false
    }
  }

  async function createClone(workspace: WorkspaceRecord, payload: WorkspaceClonePayload): Promise<WorkspaceRecord> {
    const cloneContext = context.value
    const selectedBranch = cloneContext.mode === 'git' ? payload.branch?.trim() : undefined
    const clone = await workspaceStore.cloneWorkspace(workspace.id, payload.name, selectedBranch)
    if (cloneContext.mode === 'git' && selectedBranch) {
      const repositories = cloneContext.repositories.map((repository, index) => index === 0
        ? { ...repository, branch: selectedBranch, status: 'PENDING' as const }
        : { ...repository, status: 'PENDING' as const })
      saveSourcePreparation(clone.id, { repositories })
    }
    sourceId.value = null
    return clone
  }

  function close(): void {
    if (!isCloning.value) {
      requestSerial += 1
      sourceId.value = null
      resetState()
    }
  }

  function resetState(): void {
    branches.value = []
    currentBranch.value = ''
    branchesLoading.value = false
    branchError.value = ''
    cloneError.value = ''
  }

  return {
    branchError,
    branches,
    branchesLoading,
    cloneError,
    confirm,
    context,
    currentBranch,
    dialogProjectType: computed(() => context.value.dialogProjectType),
    isCloning,
    open,
    close,
    retryBranches,
    source,
    sourceId,
  }
}
