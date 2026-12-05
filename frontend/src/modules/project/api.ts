import { apiClient, isHttpApiMode } from '@/api'
import type { ProjectModelSummary, ProjectRecord, ProjectScenario, ProjectType } from './stores/project.store'

export interface ProjectInput {
  name: string
  description: string
  type: ProjectRecord['type']
  source: string
  textModelId: string
  multimodalModelId: string
}

export interface ProjectProvisionInput {
  name: string
  description: string
  scenario: ProjectScenario
  type: ProjectType
  source: string
  textModelId: string
  multimodalModelId: string
  idempotencyKey?: string
}

export interface ProjectProvisionResponse {
  provisioningId: number | string
  projectId: number | string
  workspaceId: number | string
  sessionId: string
  status: 'READY' | 'FAILED' | string
  checkpoint: string
  sessionRoute: string | null
  workspacePath: string | null
  errorCode?: string
  errorMessage?: string
  retryable: boolean
  project?: ProjectRecord
}

export interface PlatformRootStatus {
  configured: boolean
  usable: boolean
  status: string
  message: string
}

interface BackendProjectRecord extends Omit<ProjectRecord, 'id' | 'accent' | 'textModelId' | 'multimodalModelId' | 'textModel' | 'multimodalModel'> {
  id: number | string
  textModelId?: number | string
  multimodalModelId?: number | string
  textModel?: Omit<ProjectModelSummary, 'id'> & { id: number | string }
  multimodalModel?: Omit<ProjectModelSummary, 'id'> & { id: number | string }
}

function accentForType(type: ProjectRecord['type']): string {
  return type === 'git' ? '#6ee7b7' : type === 'folder' ? '#93c5fd' : '#f9a8d4'
}

function normalizeProject(project: BackendProjectRecord): ProjectRecord {
  return {
    ...project,
    scenario: project.scenario ?? 'delivery',
    id: String(project.id),
    textModelId: String(project.textModelId ?? project.textModel?.id ?? ''),
    multimodalModelId: String(project.multimodalModelId ?? project.multimodalModel?.id ?? ''),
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
export function listProjectsRequest(): Promise<ProjectRecord[]> {
  return apiClient.get<BackendProjectRecord[]>('/projects').then((projects) => projects.map(normalizeProject))
}

/**
 * 创建项目。
 * @param input 项目资料
 * @return 新项目
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createProjectRequest(input: ProjectInput): Promise<ProjectRecord> {
  type ProjectRequestBody = Omit<ProjectInput, 'textModelId' | 'multimodalModelId'> & { textModelId: string | number; multimodalModelId: string | number }
  const modelId = (value: string) => isHttpApiMode ? Number(value) : value
  return apiClient.post<BackendProjectRecord, ProjectRequestBody>('/projects', {
    ...input,
    textModelId: modelId(input.textModelId),
    multimodalModelId: modelId(input.multimodalModelId),
  }).then(normalizeProject)
}

/**
 * 一次性创建项目、首个工作区和首个会话。
 * @param input 初始化资料
 * @return 初始化结果和会话入口
 */
export function provisionProjectRequest(input: ProjectProvisionInput): Promise<ProjectProvisionResponse> {
  type ProvisionBody = Omit<ProjectProvisionInput, 'textModelId' | 'multimodalModelId' | 'idempotencyKey'> & {
    textModelId: string | number
    multimodalModelId: string | number
    idempotencyKey: string
  }
  const modelId = (value: string) => isHttpApiMode ? Number(value) : value
  const idempotencyKey = input.idempotencyKey || (typeof globalThis.crypto?.randomUUID === 'function'
    ? globalThis.crypto.randomUUID()
    : `project-provision-${Date.now()}`)
  return apiClient.post<ProjectProvisionResponse, ProvisionBody>('/projects/provision', {
    ...input,
    textModelId: modelId(input.textModelId),
    multimodalModelId: modelId(input.multimodalModelId),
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
