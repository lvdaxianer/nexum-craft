import { apiClient, isHttpApiMode } from '@/api'
import type { WorkspaceRecord, WorkspaceSnapshot, WorkspaceTaskStatus } from './stores/workspace.store'

export type WorkspaceInput = Pick<WorkspaceRecord, 'name' | 'projectId' | 'projectName' | 'type' | 'branch' | 'path' | 'tags'>

export type WorkspaceSyncScope = 'references' | 'artifacts'
export type WorkspaceSyncState = 'synced' | 'syncing' | 'failed'

export interface WorkspaceSyncStatusRecord {
  scopeDir: WorkspaceSyncScope
  state: WorkspaceSyncState
  pendingCount: number
  lastSyncedAt: string | null
  failedCount: number
}

export interface WorkspaceSyncRetryResponse {
  scopeDir: WorkspaceSyncScope
  retriedCount: number
  status: WorkspaceSyncStatusRecord
}

interface BackendWorkspaceTask {
  id: string
  title: string
  status: WorkspaceTaskStatus
  progress: number
  message: string
  canCancel: boolean
}

interface BackendWorkspaceRecord extends Omit<WorkspaceRecord, 'id' | 'projectId' | 'agentTask'> {
  id: string
  projectId: string
  agentTask?: BackendWorkspaceTask | null
}

interface BackendSnapshot extends Omit<WorkspaceSnapshot, 'id' | 'workspaceId'> {
  id: string
  workspaceId: string
}

function normalizeWorkspace(workspace: BackendWorkspaceRecord): WorkspaceRecord {
  return {
    ...workspace,
    archived: Boolean(workspace.archived),
    id: String(workspace.id),
    projectId: String(workspace.projectId),
    agentTask: workspace.agentTask ? { ...workspace.agentTask, id: String(workspace.agentTask.id) } : undefined,
  }
}

function normalizeSnapshot(snapshot: BackendSnapshot): WorkspaceSnapshot {
  return { ...snapshot, id: String(snapshot.id), workspaceId: String(snapshot.workspaceId) }
}

/**
 * 获取工作区列表。
 * @return 工作区列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function listWorkspacesRequest(projectId?: string): Promise<WorkspaceRecord[]> {
  const options = projectId ? { query: { projectId } } : undefined
  return apiClient.get<BackendWorkspaceRecord[]>('/workspaces', options).then((workspaces) => workspaces.map(normalizeWorkspace))
}

/**
 * 获取单个工作区详情。
 * @param workspaceId 工作区标识
 * @return 工作区详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function getWorkspaceRequest(workspaceId: string): Promise<WorkspaceRecord> {
  return apiClient.get<BackendWorkspaceRecord>(`/workspaces/${workspaceId}`).then(normalizeWorkspace)
}

/**
 * 创建工作区。
 * @param input 工作区资料
 * @return 新工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createWorkspaceRequest(input: WorkspaceInput): Promise<WorkspaceRecord> {
  if (!isHttpApiMode) return apiClient.post<WorkspaceRecord, WorkspaceInput>('/workspaces', input)
  return apiClient.post<BackendWorkspaceRecord, Omit<WorkspaceInput, 'projectId' | 'projectName' | 'type' | 'path'> & { projectId: string }>('/workspaces', {
    projectId: input.projectId,
    name: input.name,
    branch: input.branch,
    tags: input.tags,
  }).then(normalizeWorkspace)
}

/**
 * 克隆工作区。
 * @param workspaceId 源工作区标识
 * @param name 新工作区名称
 * @return 克隆后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function cloneWorkspaceRequest(workspaceId: string, name: string): Promise<WorkspaceRecord> {
  return apiClient.post<BackendWorkspaceRecord, { name: string }>(`/workspaces/${workspaceId}/clone`, { name }).then(normalizeWorkspace)
}

/**
 * 取消工作区任务。
 *
 * @param workspaceId 工作区标识
 * @param taskId 任务标识
 * @returns 更新后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function cancelWorkspaceTaskRequest(workspaceId: string, taskId: string): Promise<WorkspaceRecord> {
  return apiClient.post<BackendWorkspaceRecord>(`/workspaces/${workspaceId}/tasks/${taskId}/cancel`).then(normalizeWorkspace)
}

/**
 * 重试工作区任务。
 *
 * @param workspaceId 工作区标识
 * @param taskId 任务标识
 * @returns 更新后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function retryWorkspaceTaskRequest(workspaceId: string, taskId: string): Promise<WorkspaceRecord> {
  return apiClient.post<BackendWorkspaceRecord>(`/workspaces/${workspaceId}/tasks/${taskId}/retry`).then(normalizeWorkspace)
}

/**
 * 删除工作区。
 * @param workspaceId 工作区标识
 * @return 删除结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function archiveWorkspaceRequest(workspaceId: string): Promise<WorkspaceRecord> {
  return apiClient.post<BackendWorkspaceRecord>(`/workspaces/${workspaceId}/archive`).then(normalizeWorkspace)
}

export function restoreWorkspaceRequest(workspaceId: string): Promise<WorkspaceRecord> {
  return apiClient.post<BackendWorkspaceRecord>(`/workspaces/${workspaceId}/restore`).then(normalizeWorkspace)
}

export function deleteWorkspaceRequest(workspaceId: string): Promise<{ deleted: boolean }> {
  return apiClient.delete<null>(`/workspaces/${workspaceId}`).then(() => ({ deleted: true }))
}

/**
 * 获取工作区快照。
 * @param workspaceId 工作区标识
 * @return 快照列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function listSnapshotsRequest(workspaceId: string): Promise<WorkspaceSnapshot[]> {
  return apiClient.get<BackendSnapshot[]>(`/workspaces/${workspaceId}/snapshots`).then((snapshots) => snapshots.map(normalizeSnapshot))
}

/**
 * 创建工作区快照。
 * @param workspaceId 工作区标识
 * @param name 快照名称
 * @return 新快照
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createSnapshotRequest(workspaceId: string, name: string): Promise<WorkspaceSnapshot> {
  return apiClient.post<BackendSnapshot, { name: string }>(`/workspaces/${workspaceId}/snapshots`, { name }).then(normalizeSnapshot)
}

/**
 * 恢复工作区快照。
 * @param workspaceId 工作区标识
 * @param snapshotId 快照标识
 * @return 恢复后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function restoreSnapshotRequest(workspaceId: string, snapshotId: string): Promise<WorkspaceRecord> {
  return apiClient.post<BackendWorkspaceRecord>(`/workspaces/${workspaceId}/snapshots/${snapshotId}/restore`).then(normalizeWorkspace)
}

/**
 * 获取工作区受管目录同步状态。
 * @param workspaceId 工作区标识
 * @return references/artifacts 同步状态
 */
export function getWorkspaceSyncStatusRequest(workspaceId: string): Promise<WorkspaceSyncStatusRecord[]> {
  return apiClient.get<WorkspaceSyncStatusRecord[]>(`/workspaces/${encodeURIComponent(workspaceId)}/sync-status`)
}

/**
 * 重试指定受管目录的失败同步条目。
 * @param workspaceId 工作区标识
 * @param scopeDir 受管目录
 * @return 重试结果和最新状态
 */
export function retryWorkspaceSyncRequest(workspaceId: string, scopeDir: WorkspaceSyncScope): Promise<WorkspaceSyncRetryResponse> {
  return apiClient.post<WorkspaceSyncRetryResponse, { scopeDir: WorkspaceSyncScope }>(
    `/workspaces/${encodeURIComponent(workspaceId)}/sync-retry`,
    { scopeDir },
  )
}
