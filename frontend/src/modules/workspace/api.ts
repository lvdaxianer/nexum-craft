import { apiClient, isHttpApiMode } from '@/api'
import type { WorkspaceRecord, WorkspaceSnapshot, WorkspaceTaskStatus } from './stores/workspace.store'

export type WorkspaceInput = Pick<WorkspaceRecord, 'name' | 'projectId' | 'projectName' | 'type' | 'branch' | 'path' | 'tags'>

export interface WorkspaceBranchList {
  branches: string[]
  currentBranch: string
  available: boolean
  warning: string | null
}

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

export interface WorkspaceMaterialRecord {
  filename: string
  path: string
  size: number
}

export type WorkspaceMaterialUploadStatus = 'UPLOADED' | 'FAILED'

export interface WorkspaceMaterialUploadFileResponse extends WorkspaceMaterialRecord {
  status: WorkspaceMaterialUploadStatus
  errorCode: string | null
  message: string | null
  retryable: boolean
}

export interface WorkspaceMaterialUploadResponse {
  files: WorkspaceMaterialUploadFileResponse[]
  uploadedCount: number
  failedCount: number
}

export type WorkspaceVersionKind = 'baseline' | 'manual'
export type WorkspaceVersionRef = `v${number}` | 'current'

export interface WorkspaceVersionSummary {
  id: string
  scopeDir: WorkspaceSyncScope
  kind: WorkspaceVersionKind
  versionNo: number
  label: string | null
  fileCount: number
  totalBytes: number
  manifestHash: string
  createdBy: string
  createdAt: string
}

export interface WorkspaceVersionFile {
  path: string
  blobHash: string
  sizeBytes: number
  blobIndexed: boolean
}

export interface WorkspaceVersionListResponse {
  items: WorkspaceVersionSummary[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface WorkspaceVersionDetailResponse {
  version: WorkspaceVersionSummary
  files: WorkspaceVersionFile[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface WorkspaceVersionCreateInput {
  scopeDir: WorkspaceSyncScope
  label?: string
}

export interface WorkspaceVersionRestoreInput {
  snapshotCurrent: boolean
}

export interface WorkspaceVersionRestoreResponse {
  restoredVersionId: string
  scopeDir: WorkspaceSyncScope
  snapshotVersionId: string | null
  overwrittenFileCount: number
  overwrittenBytes: number
  queuedChangeCount: number
  checkpointScheduled: boolean
  restoredAt: string
}

export type WorkspaceDiffChangeType = 'added' | 'modified' | 'deleted'

export interface WorkspaceDiffFile {
  path: string
  changeType: WorkspaceDiffChangeType
  addLines: number
  delLines: number
  sizeFrom: number
  sizeTo: number
  binary: boolean
  truncated: boolean
  contentDeferred?: boolean
}

export interface WorkspaceDiffListResponse {
  items: WorkspaceDiffFile[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface WorkspaceDiffContentResponse {
  path: string
  fromContent: string | null
  toContent: string | null
  truncated: boolean
  binary: boolean
  sizeFrom: number
  sizeTo: number
  addLines: number
  delLines: number
}

export interface WorkspaceDiffQuery {
  scopeDir: WorkspaceSyncScope
  from: WorkspaceVersionRef
  to: WorkspaceVersionRef
  page?: number
  size?: number
  signal?: AbortSignal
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

interface BackendWorkspaceCardRecord extends Omit<WorkspaceRecord, 'id' | 'projectId' | 'path' | 'agentTask'> {
  id: string
  projectId: string
}

interface BackendWorkspaceListResponse {
  items: BackendWorkspaceCardRecord[]
  page: number
  pageSize: number
  total: number
  totalPages: number
}

export interface WorkspaceListResponse {
  items: WorkspaceRecord[]
  page: number
  pageSize: number
  total: number
  totalPages: number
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

function normalizeWorkspaceCard(workspace: BackendWorkspaceCardRecord): WorkspaceRecord {
  return {
    ...workspace,
    path: '',
    archived: Boolean(workspace.archived),
    id: String(workspace.id),
    projectId: String(workspace.projectId),
  }
}

function normalizeSnapshot(snapshot: BackendSnapshot): WorkspaceSnapshot {
  return { ...snapshot, id: String(snapshot.id), workspaceId: String(snapshot.workspaceId) }
}

/**
 * 获取工作区列表。
 * @param projectId 项目筛选条件
 * @param page 页码，从 1 开始
 * @param pageSize 每页数量，最大 100
 * @return 工作区列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function listWorkspacesRequest(
  projectId?: string,
  page = 1,
  pageSize = 50,
): Promise<WorkspaceListResponse> {
  const options = {
    query: {
      ...(projectId ? { projectId } : {}),
      page,
      pageSize,
    },
  }
  return apiClient.get<BackendWorkspaceListResponse>('/workspaces', options).then((response) => ({
    ...response,
    items: response.items.map(normalizeWorkspaceCard),
  }))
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
 * 查询 Git 工作区远程分支。
 * @param workspaceId 工作区标识
 * @return 分支列表及降级提示
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
export function listWorkspaceBranchesRequest(workspaceId: string): Promise<WorkspaceBranchList> {
  return apiClient.get<WorkspaceBranchList>(`/workspaces/${workspaceId}/branches`)
}

/**
 * 按指定分支 Fork 工作区。
 * @param workspaceId 源工作区标识
 * @param name 新工作区名称
 * @param branch Git Fork 目标分支
 * @return 克隆后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
export function cloneWorkspaceRequest(workspaceId: string, name: string, branch?: string): Promise<WorkspaceRecord> {
  return apiClient.post<BackendWorkspaceRecord, { name: string; branch?: string }>(`/workspaces/${workspaceId}/clone`, { name, branch }).then(normalizeWorkspace)
}

/**
 * 修改工作区名称。
 * @param workspaceId 工作区标识
 * @param name 新名称
 * @return 修改后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
export function renameWorkspaceRequest(workspaceId: string, name: string): Promise<WorkspaceRecord> {
  return apiClient.patch<BackendWorkspaceRecord, { name: string }>(`/workspaces/${workspaceId}/name`, { name }).then(normalizeWorkspace)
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
 * 查询工作区 references/raw 下的资料。
 * @param workspaceId 工作区标识
 * @return 当前已落盘的资料列表
 */
export function listWorkspaceMaterialsRequest(workspaceId: string): Promise<WorkspaceMaterialRecord[]> {
  return apiClient.get<WorkspaceMaterialRecord[]>(`/workspaces/${encodeURIComponent(workspaceId)}/materials`)
}

/**
 * 批量上传工作区资料。
 * @param workspaceId 工作区标识
 * @param files 要上传的文件
 * @return 每个文件的独立处理结果
 */
export function uploadWorkspaceMaterialsRequest(
  workspaceId: string,
  files: File[],
): Promise<WorkspaceMaterialUploadResponse> {
  const form = new FormData()
  files.forEach((file) => form.append('files', file, file.name))
  return apiClient.post<WorkspaceMaterialUploadResponse, FormData>(
    `/workspaces/${encodeURIComponent(workspaceId)}/materials`,
    form,
  )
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

/** 查询工作区受管目录的版本时间线。 */
export function listWorkspaceVersionsRequest(
  workspaceId: string,
  scopeDir: WorkspaceSyncScope,
  page = 0,
  size = 20,
): Promise<WorkspaceVersionListResponse> {
  return apiClient.get<WorkspaceVersionListResponse>(
    `/workspaces/${encodeURIComponent(workspaceId)}/versions`,
    { query: { scopeDir, page, size } },
  )
}

/** 查询版本 manifest 文件清单。 */
export function getWorkspaceVersionDetailRequest(
  workspaceId: string,
  versionId: string,
  page = 0,
  size = 50,
): Promise<WorkspaceVersionDetailResponse> {
  return apiClient.get<WorkspaceVersionDetailResponse>(
    `/workspaces/${encodeURIComponent(workspaceId)}/versions/${encodeURIComponent(versionId)}`,
    { query: { page, size } },
  )
}

/** 生成一个手动工作区版本。 */
export function createWorkspaceVersionRequest(
  workspaceId: string,
  input: WorkspaceVersionCreateInput,
): Promise<WorkspaceVersionSummary> {
  const body = input.label?.trim() ? { ...input, label: input.label.trim() } : { scopeDir: input.scopeDir }
  return apiClient.post<WorkspaceVersionSummary, WorkspaceVersionCreateInput>(
    `/workspaces/${encodeURIComponent(workspaceId)}/versions`,
    body,
  )
}

/** 删除一个 manual 版本。 */
export function deleteWorkspaceVersionRequest(workspaceId: string, versionId: string): Promise<{ deleted: boolean }> {
  return apiClient.delete<null>(
    `/workspaces/${encodeURIComponent(workspaceId)}/versions/${encodeURIComponent(versionId)}`,
  ).then(() => ({ deleted: true }))
}

/** 恢复一个版本，可选地先保存当前工作副本。 */
export function restoreWorkspaceVersionRequest(
  workspaceId: string,
  versionId: string,
  input: WorkspaceVersionRestoreInput,
): Promise<WorkspaceVersionRestoreResponse> {
  return apiClient.post<WorkspaceVersionRestoreResponse, WorkspaceVersionRestoreInput>(
    `/workspaces/${encodeURIComponent(workspaceId)}/versions/${encodeURIComponent(versionId)}/restore`,
    input,
  )
}

/** 查询两个版本引用之间的文件级差异。 */
export function getWorkspaceDiffRequest(
  workspaceId: string,
  query: WorkspaceDiffQuery,
): Promise<WorkspaceDiffListResponse> {
  const { signal, ...params } = query
  return apiClient.get<WorkspaceDiffListResponse>(
    `/workspaces/${encodeURIComponent(workspaceId)}/diff`,
    { query: params, signal },
  )
}

/** 查询一个文件的文本/二进制内容差异。 */
export function getWorkspaceDiffFileRequest(
  workspaceId: string,
  query: Omit<WorkspaceDiffQuery, 'page' | 'size'> & { path: string },
): Promise<WorkspaceDiffContentResponse> {
  const { signal, ...params } = query
  return apiClient.get<WorkspaceDiffContentResponse>(
    `/workspaces/${encodeURIComponent(workspaceId)}/diff/file`,
    { query: params, signal },
  )
}
