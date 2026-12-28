import { apiClient } from '@/api'
import type { ProjectModelSummary, ProjectRecord, ProjectScenario, ProjectType } from './stores/project.store'
import type { SourcePreparationRepository } from '@/modules/session/source-preparation'

export interface ProjectInput {
  name: string
  description: string
  type: ProjectRecord['type']
  source: string
  textModelId: string
  multimodalModelId: string
  repositories?: ProjectRepositoryInput[]
}

export interface ProjectRepositoryRecord {
  source: string
  purpose?: string | null
  branch: string
  directoryName: string
  status?: 'PENDING' | 'PROCESSING' | 'READY' | 'FAILED' | string
  errorCode?: string | null
  errorMessage?: string | null
  retryable?: boolean
}

export interface ProjectRepositoryInput {
  source: string
  purpose?: string
  branch?: string
}

export interface ProjectMetadataInput {
  name: string
  description: string
}

export interface ProjectRepositoryUpdateInput {
  name: string
  description: string
  scenario: ProjectScenario
  type: ProjectType
  source: string
  textModelId: string
  multimodalModelId: string
  repositories: ProjectRepositoryInput[]
}

export interface ProjectProvisionInput {
  name: string
  description: string
  scenario: ProjectScenario
  type: ProjectType
  source: string
  branch?: string
  textModelId: string
  multimodalModelId: string
  idempotencyKey?: string
  templateId?: string
  templateVersion?: number
  promptId?: string
  skillIds?: string[]
  repositories?: ProjectRepositoryInput[]
}

export interface ProjectProvisionResponse {
  provisioningId: string
  projectId: string
  workspaceId: string
  sessionId: string
  status: 'READY' | 'FAILED' | string
  checkpoint: string
  sessionRoute: string | null
  workspacePath: string | null
  errorCode?: string
  errorMessage?: string
  retryable: boolean
  repositories?: SourcePreparationRepository[]
  project?: ProjectRecord
}

export interface PlatformRootStatus {
  configured: boolean
  usable: boolean
  status: string
  message: string
}

export const DEFAULT_PROJECT_PAGE = 1
export const DEFAULT_PROJECT_PAGE_SIZE = 10
export const MAX_PROJECT_PAGE_SIZE = 100

export interface ProjectListQuery {
  page?: number
  pageSize?: number
  like?: string
  archived?: boolean
}

export interface ProjectPage {
  items: ProjectRecord[]
  page: number
  pageSize: number
  total: number
  totalPages: number
}

/**
 * 项目页签汇总数量。
 */
export interface ProjectSummary {
  activeCount: number
  archivedCount: number
}

export interface ProjectOption {
  id: string
  name: string
  archived: boolean
}

interface BackendProjectRecord extends Omit<ProjectRecord, 'id' | 'accent' | 'textModelId' | 'multimodalModelId' | 'textModel' | 'multimodalModel'> {
  id: string
  textModelId?: string
  multimodalModelId?: string
  templateId?: string
  templateVersion?: number
  templateName?: string
  textModel?: Omit<ProjectModelSummary, 'id'> & { id: string }
  multimodalModel?: Omit<ProjectModelSummary, 'id'> & { id: string }
}

interface BackendProjectPage {
  items: BackendProjectRecord[]
  page: number
  pageSize: number
  total: number
  totalPages: number
}

interface BackendProjectOption {
  id: string
  name: string
  archived?: boolean
}

function accentForType(type: ProjectRecord['type']): string {
  return type === 'git' ? '#6ee7b7' : type === 'folder' ? '#93c5fd' : '#f9a8d4'
}

function normalizeProject(project: BackendProjectRecord): ProjectRecord {
  return {
    ...project,
    scenario: project.scenario ?? 'delivery',
    archived: Boolean(project.archived),
    id: String(project.id),
    textModelId: String(project.textModelId ?? project.textModel?.id ?? ''),
    multimodalModelId: String(project.multimodalModelId ?? project.multimodalModel?.id ?? ''),
    templateId: project.templateId ? String(project.templateId) : undefined,
    templateVersion: project.templateVersion,
    textModel: project.textModel ? { ...project.textModel, id: String(project.textModel.id) } : undefined,
    multimodalModel: project.multimodalModel ? { ...project.multimodalModel, id: String(project.multimodalModel.id) } : undefined,
    accent: accentForType(project.type),
  }
}

/**
 * 获取项目列表。
 * @return 项目列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function listProjectsRequest(query: ProjectListQuery = {}): Promise<ProjectPage> {
  const page = Math.max(DEFAULT_PROJECT_PAGE, query.page ?? DEFAULT_PROJECT_PAGE)
  const pageSize = Math.min(MAX_PROJECT_PAGE_SIZE, Math.max(1, query.pageSize ?? DEFAULT_PROJECT_PAGE_SIZE))
  return apiClient.get<BackendProjectPage>('/projects', {
    query: {
      page,
      size: pageSize,
      like: query.like?.trim() || undefined,
      archived: query.archived ?? false,
    },
  }).then((result) => ({
    items: result.items.map(normalizeProject),
    page: result.page,
    pageSize: result.pageSize,
    total: result.total,
    totalPages: result.totalPages,
  }))
}

/**
 * 获取项目页签汇总数量。
 * @return 未归档与已归档项目数量
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
export function getProjectSummaryRequest(): Promise<ProjectSummary> {
  return apiClient.get<ProjectSummary>('/projects/summary')
}

/** 获取项目筛选器的轻量选项，调用方在真正展开筛选器时触发。 */
export function listProjectOptionsRequest(): Promise<ProjectOption[]> {
  return apiClient.get<BackendProjectOption[]>('/projects/options').then((items) => items.map((item) => ({
    id: String(item.id),
    name: item.name,
    archived: Boolean(item.archived),
  })))
}

/**
 * 获取单个项目详情。
 * @param projectId 项目标识
 * @return 项目详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function getProjectRequest(projectId: string): Promise<ProjectRecord> {
  return apiClient.get<BackendProjectRecord>(`/projects/${projectId}`).then(normalizeProject)
}

/**
 * 创建项目。
 * @param input 项目资料
 * @return 新项目
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createProjectRequest(input: ProjectInput): Promise<ProjectRecord> {
  return apiClient.post<BackendProjectRecord, ProjectInput>('/projects', input).then(normalizeProject)
}

/**
 * 更新项目名称和描述。
 * @param projectId 项目标识
 * @param input 项目资料
 * @return 更新后的项目
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
export function updateProjectMetadataRequest(projectId: string, input: ProjectMetadataInput): Promise<ProjectRecord> {
  return apiClient.patch<BackendProjectRecord, ProjectMetadataInput>(`/projects/${projectId}/metadata`, input).then(normalizeProject)
}

/**
 * 更新项目完整 Git 仓库配置，并让服务端执行原子校验。
 *
 * @param projectId 项目标识
 * @param input 项目资料与完整仓库列表
 * @return 服务端返回的最新项目
 */
export function updateProjectRepositoriesRequest(
  projectId: string,
  input: ProjectRepositoryUpdateInput,
): Promise<ProjectRecord> {
  return apiClient.put<BackendProjectRecord, ProjectRepositoryUpdateInput>(
    `/projects/${projectId}`,
    input,
  ).then(normalizeProject)
}

/**
 * 一次性创建项目、首个工作区和首个会话。
 * @param input 初始化资料
 * @return 初始化结果和会话入口
 */
export function archiveProjectRequest(projectId: string): Promise<ProjectRecord> {
  return apiClient.post<BackendProjectRecord>(`/projects/${projectId}/archive`).then(normalizeProject)
}

export function restoreProjectRequest(projectId: string): Promise<ProjectRecord> {
  return apiClient.post<BackendProjectRecord>(`/projects/${projectId}/restore`).then(normalizeProject)
}

/**
 * 逻辑删除已归档项目。
 * @param projectId 项目标识
 * @return 删除完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
export function deleteProjectRequest(projectId: string): Promise<void> {
  return apiClient.delete<null>(`/projects/${projectId}`).then(() => undefined)
}

export function provisionProjectRequest(input: ProjectProvisionInput): Promise<ProjectProvisionResponse> {
  type ProvisionBody = Omit<ProjectProvisionInput, 'idempotencyKey'> & {
    idempotencyKey: string
  }
  const idempotencyKey = input.idempotencyKey || (typeof globalThis.crypto?.randomUUID === 'function'
    ? globalThis.crypto.randomUUID()
    : `project-provision-${Date.now()}`)
  return apiClient.post<ProjectProvisionResponse, ProvisionBody>('/projects/provision', {
    ...input,
    textModelId: input.textModelId,
    multimodalModelId: input.multimodalModelId,
    idempotencyKey,
  })
}

/**
 * 查询平台根目录状态。
 * @return 根目录可用性
 */
export function getPlatformRootStatusRequest(): Promise<PlatformRootStatus> {
  return apiClient.get<PlatformRootStatus>('/platform/root-status')
}
