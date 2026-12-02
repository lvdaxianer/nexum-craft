import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { cloneWorkspaceRequest, createSnapshotRequest, createWorkspaceRequest, deleteWorkspaceRequest, listSnapshotsRequest, listWorkspacesRequest, restoreSnapshotRequest, type WorkspaceInput } from '../api'
import { workspaceFixtures, workspaceSnapshotFixtures } from '@/mock/fixtures/workspace.fixture'

export type WorkspaceStatus = 'ready' | 'running' | 'paused'

export interface WorkspaceRecord {
  id: string
  name: string
  projectId: string
  projectName: string
  type: 'git' | 'folder' | 'blank'
  branch: string
  path: string
  status: WorkspaceStatus
  tags: string[]
  updatedAt: string
  agentTask?: string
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

export const useWorkspaceStore = defineStore('workspace', () => {
  const workspaceState = shallowRef([...workspaceFixtures])
  const snapshotState = shallowRef([...workspaceSnapshotFixtures])
  const isRefreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const workspaceCount = computed(() => workspaceState.value.length)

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
    const snapshots = await listSnapshotsRequest(workspaceId)
    snapshotState.value = [...snapshotState.value.filter((snapshot) => snapshot.workspaceId !== workspaceId), ...snapshots]
    return snapshots
  }

  async function createSnapshot(workspaceId: string, name: string) {
    const snapshot = await createSnapshotRequest(workspaceId, name)
    snapshotState.value = [snapshot, ...snapshotState.value]
    return snapshot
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

  return { cloneWorkspace, createSnapshot, createWorkspace, deleteWorkspace, errorMessage, getSnapshots, getWorkspaceById, isRefreshing, loadSnapshots, loadWorkspaces, restoreSnapshot, snapshotState, workspaceCount, workspaceState }
})
