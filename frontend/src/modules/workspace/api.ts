import { apiClient } from '@/api'
import type { WorkspaceRecord, WorkspaceSnapshot } from './stores/workspace.store'

export type WorkspaceInput = Pick<WorkspaceRecord, 'name' | 'projectId' | 'projectName' | 'type' | 'branch' | 'path' | 'tags'>

/**
 * 获取工作区列表。
 * @return 工作区列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function listWorkspacesRequest(): Promise<WorkspaceRecord[]> {
  return apiClient.get<WorkspaceRecord[]>('/workspaces')
}

/**
 * 创建工作区。
 * @param input 工作区资料
 * @return 新工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createWorkspaceRequest(input: WorkspaceInput): Promise<WorkspaceRecord> {
  return apiClient.post<WorkspaceRecord, WorkspaceInput>('/workspaces', input)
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
  return apiClient.post<WorkspaceRecord, { name: string }>(`/workspaces/${workspaceId}/clone`, { name })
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
  return apiClient.post<WorkspaceRecord>(`/workspaces/${workspaceId}/tasks/${taskId}/cancel`)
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
  return apiClient.post<WorkspaceRecord>(`/workspaces/${workspaceId}/tasks/${taskId}/retry`)
}

/**
 * 删除工作区。
 * @param workspaceId 工作区标识
 * @return 删除结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function deleteWorkspaceRequest(workspaceId: string): Promise<{ deleted: boolean }> {
  return apiClient.delete<{ deleted: boolean }>(`/workspaces/${workspaceId}`)
}

/**
 * 获取工作区快照。
 * @param workspaceId 工作区标识
 * @return 快照列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function listSnapshotsRequest(workspaceId: string): Promise<WorkspaceSnapshot[]> {
  return apiClient.get<WorkspaceSnapshot[]>(`/workspaces/${workspaceId}/snapshots`)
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
  return apiClient.post<WorkspaceSnapshot, { name: string }>(`/workspaces/${workspaceId}/snapshots`, { name })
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
  return apiClient.post<WorkspaceRecord>(`/workspaces/${workspaceId}/snapshots/${snapshotId}/restore`)
}
