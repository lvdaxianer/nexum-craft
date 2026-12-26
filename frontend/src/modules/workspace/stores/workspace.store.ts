import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { archiveWorkspaceRequest, cancelWorkspaceTaskRequest, cloneWorkspaceRequest, getWorkspaceRequest, renameWorkspaceRequest, restoreWorkspaceRequest, createSnapshotRequest, createWorkspaceRequest, deleteWorkspaceRequest, listSnapshotsRequest, listWorkspacesRequest, restoreSnapshotRequest, retryWorkspaceTaskRequest, type WorkspaceInput } from '../api'
import { workspaceFixtures, workspaceSnapshotFixtures } from '@/mock/fixtures/workspace.fixture'
import { translate } from '@/i18n'

export type WorkspaceStatus = 'ready' | 'running' | 'paused'
export type WorkspaceTaskStatus = 'queued' | 'processing' | 'completed' | 'failed' | 'cancelled'

export interface WorkspaceTask {
  id: string
  title: string
  status: WorkspaceTaskStatus
  progress: number
  message: string
  canCancel: boolean
}

export interface WorkspaceRecord {
  id: string
  name: string
  projectId: string
  projectName: string
  type: 'git' | 'folder' | 'blank'
  branch: string
  path: string
  status: WorkspaceStatus
  archived?: boolean
  tags: string[]
  updatedAt: string
  agentTask?: WorkspaceTask
}

export interface WorkspaceSnapshot {
  id: string
  workspaceId: string
  name: string
  createdAt: string
  size: string
}

export interface ProjectWorkspaceState {
  items: WorkspaceRecord[]
  loaded: boolean
  loading: boolean
  error: string
  revision: number
}

export interface WorkspaceDetailState {
  workspace?: WorkspaceRecord
  loading: boolean
  error: string
  revision: number
}

export const workspaceStatusLabels: Record<WorkspaceStatus, string> = {
  get ready() { return translate('ws.stateReady') },
  get running() { return translate('ws.stateRunning') },
  get paused() { return translate('ws.statePaused') },
}

export const workspaceTaskStatusLabels: Record<WorkspaceTaskStatus, string> = {
  get queued() { return translate('ws.stateQueued') },
  get processing() { return translate('ws.stateProcessing') },
  get completed() { return translate('ws.stateCompleted') },
  get failed() { return translate('ws.stateFailed') },
  get cancelled() { return translate('ws.stateCancelled') },
}

export const useWorkspaceStore = defineStore('workspace', () => {
  const workspaceState = shallowRef<WorkspaceRecord[]>(isHttpApiMode ? [] : [...workspaceFixtures])
  const snapshotState = shallowRef<WorkspaceSnapshot[]>(isHttpApiMode ? [] : [...workspaceSnapshotFixtures])
  const isRefreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const pendingTaskIds = shallowRef(new Set<string>())
  const projectWorkspaceStates = shallowRef<Record<string, ProjectWorkspaceState>>({})
  const workspaceDetailStates = shallowRef<Record<string, WorkspaceDetailState>>({})
  const workspaceCount = computed(() => workspaceState.value.length)

  function reset() {
    workspaceState.value = isHttpApiMode ? [] : [...workspaceFixtures]
    snapshotState.value = isHttpApiMode ? [] : [...workspaceSnapshotFixtures]
    projectWorkspaceStates.value = {}
    workspaceDetailStates.value = {}
    pendingTaskIds.value = new Set<string>()
    errorMessage.value = ''
  }

  function getProjectWorkspaceState(projectId: string): ProjectWorkspaceState {
    return projectWorkspaceStates.value[projectId] ?? { items: [], loaded: false, loading: false, error: '', revision: 0 }
  }

  function getWorkspaceDetailState(workspaceId: string): WorkspaceDetailState {
    return workspaceDetailStates.value[workspaceId] ?? { loading: false, error: '', revision: 0 }
  }

  function updateProjectWorkspaceState(projectId: string, patch: Partial<ProjectWorkspaceState>) {
    projectWorkspaceStates.value = { ...projectWorkspaceStates.value, [projectId]: { ...getProjectWorkspaceState(projectId), ...patch } }
  }

  function updateWorkspaceDetailState(workspaceId: string, patch: Partial<WorkspaceDetailState>) {
    workspaceDetailStates.value = { ...workspaceDetailStates.value, [workspaceId]: { ...getWorkspaceDetailState(workspaceId), ...patch } }
  }

  function mergeWorkspaces(workspaces: WorkspaceRecord[]) {
    const incoming = new Map(workspaces.map((workspace) => [workspace.id, workspace]))
    const existingIds = new Set(workspaceState.value.map((workspace) => workspace.id))
    workspaceState.value = [
      ...workspaceState.value.map((workspace) => incoming.get(workspace.id) ?? workspace),
      ...workspaces.filter((workspace) => !existingIds.has(workspace.id)),
    ]
  }

  /**
   * 将未知异常转换为工作区任务错误提示。
   *
   * @param error API 异常
   * @returns 用户可读错误信息
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function getTaskErrorMessage(error: unknown) {
    return error instanceof Error ? error.message : translate('ws.taskActionFailed')
  }

  /**
   * 判断任务是否允许取消。
   *
   * @param status 任务状态
   * @returns 是否可以取消
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function canCancelTask(status: WorkspaceTaskStatus) {
    return status === 'queued' || status === 'processing'
  }

  /**
   * 判断任务是否允许重试。
   *
   * @param status 任务状态
   * @returns 是否可以重试
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function canRetryTask(status: WorkspaceTaskStatus) {
    return status === 'failed' || status === 'cancelled'
  }

  /**
   * 更新指定工作区对象，保持列表中的稳定标识。
   *
   * @param workspace 更新后的工作区
   * @returns void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function replaceWorkspace(workspace: WorkspaceRecord) {
    mergeWorkspaces([workspace])
    const detailState = getWorkspaceDetailState(workspace.id)
    if (detailState.workspace) updateWorkspaceDetailState(workspace.id, { workspace })
    Object.entries(projectWorkspaceStates.value).forEach(([projectId, state]) => {
      if (state.items.some((item) => item.id === workspace.id)) {
        updateProjectWorkspaceState(projectId, { items: state.items.map((item) => item.id === workspace.id ? workspace : item) })
      }
    })
  }

  /**
   * 设置任务请求的忙碌标识。
   *
   * @param workspaceId 工作区标识
   * @param isPending 是否忙碌
   * @returns void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function setTaskPending(workspaceId: string, isPending: boolean) {
    const nextIds = new Set(pendingTaskIds.value)
    if (isPending) nextIds.add(workspaceId)
    else nextIds.delete(workspaceId)
    pendingTaskIds.value = nextIds
  }

  /**
   * 从 API 刷新工作区列表，并保留刷新前的内容。
   * @return 是否刷新成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function loadWorkspaces() {
    if (isRefreshing.value) return false
    isRefreshing.value = true
    errorMessage.value = ''
    try {
      workspaceState.value = await listWorkspacesRequest()
      return true
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : translate('ws.listLoadFailed')
      return false
    } finally {
      isRefreshing.value = false
    }
  }

  async function loadWorkspacesByProject(projectId: string) {
    const revision = getProjectWorkspaceState(projectId).revision + 1
    updateProjectWorkspaceState(projectId, { loading: true, error: '', revision })
    try {
      const workspaces = await listWorkspacesRequest(projectId)
      if (getProjectWorkspaceState(projectId).revision !== revision) return []
      mergeWorkspaces(workspaces)
      updateProjectWorkspaceState(projectId, { items: workspaces, loaded: true, loading: false, error: '' })
      return workspaces
    } catch (error) {
      if (getProjectWorkspaceState(projectId).revision === revision) {
        updateProjectWorkspaceState(projectId, { loading: false, error: error instanceof Error ? error.message : translate('ws.projectWsLoadFailed') })
      }
      return []
    }
  }

  async function loadWorkspaceDetail(id: string) {
    const revision = getWorkspaceDetailState(id).revision + 1
    updateWorkspaceDetailState(id, { loading: true, error: '', revision })
    try {
      const workspace = await getWorkspaceRequest(id)
      if (getWorkspaceDetailState(id).revision !== revision) return undefined
      replaceWorkspace(workspace)
      updateWorkspaceDetailState(id, { workspace, loading: false, error: '' })
      return workspace
    } catch (error) {
      if (getWorkspaceDetailState(id).revision === revision) {
        updateWorkspaceDetailState(id, { loading: false, error: error instanceof Error ? error.message : translate('ws.detailLoadFailed') })
      }
      return undefined
    }
  }

  function getWorkspaceById(id: string) {
    return getWorkspaceDetailState(id).workspace ?? workspaceState.value.find((workspace) => workspace.id === id)
  }

  function getWorkspacesByProject(projectId: string) {
    const state = getProjectWorkspaceState(projectId)
    return state.loaded || isHttpApiMode ? state.items : workspaceState.value.filter((workspace) => workspace.projectId === projectId)
  }

  /**
   * 查询工作区任务操作是否正在进行。
   *
   * @param workspaceId 工作区标识
   * @returns 是否正在请求
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function isTaskPending(workspaceId: string) {
    return pendingTaskIds.value.has(workspaceId)
  }

  /**
   * 取消排队中或处理中的工作区任务。
   *
   * @param workspaceId 工作区标识
   * @returns 是否取消成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function cancelTask(workspaceId: string) {
    const task = getWorkspaceById(workspaceId)?.agentTask
    if (!task || !canCancelTask(task.status) || isTaskPending(workspaceId)) return false
    setTaskPending(workspaceId, true)
    try {
      replaceWorkspace(await cancelWorkspaceTaskRequest(workspaceId, task.id))
      return true
    } catch (error) {
      errorMessage.value = getTaskErrorMessage(error)
      return false
    } finally {
      setTaskPending(workspaceId, false)
    }
  }

  /**
   * 重试失败或已取消的工作区任务。
   *
   * @param workspaceId 工作区标识
   * @returns 是否提交成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function retryTask(workspaceId: string) {
    const task = getWorkspaceById(workspaceId)?.agentTask
    if (!task || !canRetryTask(task.status) || isTaskPending(workspaceId)) return false
    setTaskPending(workspaceId, true)
    try {
      replaceWorkspace(await retryWorkspaceTaskRequest(workspaceId, task.id))
      return true
    } catch (error) {
      errorMessage.value = getTaskErrorMessage(error)
      return false
    } finally {
      setTaskPending(workspaceId, false)
    }
  }

  async function archiveWorkspace(id: string) {
    const updated = await archiveWorkspaceRequest(id)
    replaceWorkspace(updated)
    return updated
  }

  async function restoreWorkspace(id: string) {
    const updated = await restoreWorkspaceRequest(id)
    replaceWorkspace(updated)
    return updated
  }

  async function cloneWorkspace(id: string, name: string, branch?: string) {
    const clone = await cloneWorkspaceRequest(id, name, branch)
    workspaceState.value = [clone, ...workspaceState.value]
    return clone
  }

  /**
   * 修改工作区名称并合并服务端返回的单条记录。
   * @param id 工作区标识
   * @param name 新名称
   * @returns 修改后的工作区
   * @author lvdaxianer@yeah.net
   * @date 2026-12-14
   */
  async function renameWorkspace(id: string, name: string) {
    try {
      const updated = await renameWorkspaceRequest(id, name)
      replaceWorkspace(updated)
      errorMessage.value = ''
      return updated
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : translate('ws.renameFailed')
      throw error
    }
  }

  async function createWorkspace(input: WorkspaceInput) {
    const workspace = await createWorkspaceRequest(input)
    workspaceState.value = [workspace, ...workspaceState.value]
    return workspace
  }

  function getSnapshots(workspaceId: string) {
    return snapshotState.value.filter((snapshot) => snapshot.workspaceId === workspaceId)
  }

  /**
   * 从 API 刷新指定工作区快照，并保留其他工作区数据。
   * @param workspaceId 工作区标识
   * @return 指定工作区快照
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function loadSnapshots(workspaceId: string) {
    try {
      const snapshots = await listSnapshotsRequest(workspaceId)
      snapshotState.value = [...snapshotState.value.filter((snapshot) => snapshot.workspaceId !== workspaceId), ...snapshots]
      errorMessage.value = ''
      return snapshots
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : translate('ws.snapshotsLoadFailed')
      return []
    }
  }

  async function createSnapshot(workspaceId: string, name: string) {
    try {
      const snapshot = await createSnapshotRequest(workspaceId, name)
      snapshotState.value = [snapshot, ...snapshotState.value]
      errorMessage.value = ''
      return snapshot
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : translate('ws.snapshotCreateFailed2')
      throw error
    }
  }

  async function restoreSnapshot(workspaceId: string, snapshotId: string) {
    const restored = await restoreSnapshotRequest(workspaceId, snapshotId)
    workspaceState.value = workspaceState.value.map((item) => item.id === workspaceId ? restored : item)
    return true
  }

  async function deleteWorkspace(id: string) {
    await deleteWorkspaceRequest(id)
    workspaceState.value = workspaceState.value.filter((workspace) => workspace.id !== id)
    snapshotState.value = snapshotState.value.filter((snapshot) => snapshot.workspaceId !== id)
    projectWorkspaceStates.value = Object.fromEntries(
      Object.entries(projectWorkspaceStates.value).map(([projectId, state]) => [
        projectId,
        { ...state, items: state.items.filter((workspace) => workspace.id !== id) },
      ]),
    )
    const nextDetails = { ...workspaceDetailStates.value }
    delete nextDetails[id]
    workspaceDetailStates.value = nextDetails
    return true
  }

  return { archiveWorkspace, cancelTask, cloneWorkspace, renameWorkspace, restoreWorkspace, createSnapshot, createWorkspace, deleteWorkspace, errorMessage, getProjectWorkspaceState, getSnapshots, getWorkspaceById, getWorkspaceDetailState, getWorkspacesByProject, isRefreshing, isTaskPending, loadSnapshots, loadWorkspaceDetail, loadWorkspaces, loadWorkspacesByProject, pendingTaskIds, reset, retryTask, restoreSnapshot, snapshotState, workspaceCount, workspaceState }
})
