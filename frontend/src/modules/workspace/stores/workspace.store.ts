import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { archiveWorkspaceRequest, cancelWorkspaceTaskRequest, cloneWorkspaceRequest, restoreWorkspaceRequest, createSnapshotRequest, createWorkspaceRequest, deleteWorkspaceRequest, listSnapshotsRequest, listWorkspacesRequest, restoreSnapshotRequest, retryWorkspaceTaskRequest, type WorkspaceInput } from '../api'
import { workspaceFixtures, workspaceSnapshotFixtures } from '@/mock/fixtures/workspace.fixture'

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

export const workspaceStatusLabels: Record<WorkspaceStatus, string> = {
  ready: '就绪',
  running: '运行中',
  paused: '已暂停',
}

export const workspaceTaskStatusLabels: Record<WorkspaceTaskStatus, string> = {
  queued: '排队中',
  processing: '处理中',
  completed: '已完成',
  failed: '失败',
  cancelled: '已取消',
}

export const useWorkspaceStore = defineStore('workspace', () => {
  const workspaceState = shallowRef<WorkspaceRecord[]>(isHttpApiMode ? [] : [...workspaceFixtures])
  const snapshotState = shallowRef<WorkspaceSnapshot[]>(isHttpApiMode ? [] : [...workspaceSnapshotFixtures])
  const isRefreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const pendingTaskIds = shallowRef(new Set<string>())
  const workspaceCount = computed(() => workspaceState.value.length)

  /**
   * 将未知异常转换为工作区任务错误提示。
   *
   * @param error API 异常
   * @returns 用户可读错误信息
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function getTaskErrorMessage(error: unknown) {
    return error instanceof Error ? error.message : '工作区任务操作失败，请重试。'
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
    workspaceState.value = workspaceState.value.map((item) => item.id === workspace.id ? workspace : item)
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
      errorMessage.value = error instanceof Error ? error.message : '工作区列表加载失败，请重试。'
      return false
    } finally {
      isRefreshing.value = false
    }
  }

  function getWorkspaceById(id: string) {
    return workspaceState.value.find((workspace) => workspace.id === id)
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

  async function cloneWorkspace(id: string, name: string) {
    const clone = await cloneWorkspaceRequest(id, name)
    workspaceState.value = [clone, ...workspaceState.value]
    return clone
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
      errorMessage.value = error instanceof Error ? error.message : '工作区快照加载失败，请重试。'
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
      errorMessage.value = error instanceof Error ? error.message : '工作区快照创建失败，请重试。'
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
    return true
  }

  return { archiveWorkspace, cancelTask, cloneWorkspace, restoreWorkspace, createSnapshot, createWorkspace, deleteWorkspace, errorMessage, getSnapshots, getWorkspaceById, isRefreshing, isTaskPending, loadSnapshots, loadWorkspaces, pendingTaskIds, retryTask, restoreSnapshot, snapshotState, workspaceCount, workspaceState }
})
