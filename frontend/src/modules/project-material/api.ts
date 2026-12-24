import { apiClient } from '@/api'

export type MaterialStatus = 'ACTIVE' | 'DEPRECATED'

export interface ProjectMaterialSummary {
  id: string
  projectId: string
  title: string
  originalFilename?: string | null
  contentType?: string | null
  fileSize?: number | null
  downloadable?: boolean
  groupName: string | null
  tags: string[]
  status: MaterialStatus
  aiSearchable: boolean
  currentVersion: number
  version: number
  updatedAt: string
}

export interface ProjectMaterial extends ProjectMaterialSummary {
  content: string
  createdAt: string
}

export interface MaterialPage {
  items: ProjectMaterialSummary[]
  page: number
  pageSize: number
  total: number
  totalPages: number
}

export interface ProjectMaterialInput {
  title: string
  content: string
  groupName?: string | null
  tags?: string[]
  version?: number
  aiSearchable?: boolean
}

function materialPath(projectId: string, suffix = '') {
  return `/projects/${encodeURIComponent(projectId)}/materials${suffix}`
}

export function listProjectMaterialsRequest(projectId: string, query: { keyword?: string; includeDeprecated?: boolean; page?: number; pageSize?: number } = {}) {
  return apiClient.get<MaterialPage>(materialPath(projectId), { query })
}

export function getProjectMaterialRequest(projectId: string, materialId: string) {
  return apiClient.get<ProjectMaterial>(materialPath(projectId, `/${encodeURIComponent(materialId)}`))
}

export function createProjectMaterialRequest(projectId: string, input: ProjectMaterialInput) {
  return apiClient.post<ProjectMaterial>(materialPath(projectId), input)
}

export function updateProjectMaterialRequest(projectId: string, materialId: string, input: ProjectMaterialInput & { version: number }) {
  return apiClient.put<ProjectMaterial>(materialPath(projectId, `/${encodeURIComponent(materialId)}`), input)
}

export function uploadProjectMaterialRequest(projectId: string, file: File, groupName?: string, tags?: string[]) {
  const form = new FormData()
  form.append('file', file)
  if (groupName?.trim()) form.append('groupName', groupName.trim())
  if (tags?.length) form.append('tags', tags.join(','))
  return apiClient.post<ProjectMaterial>(materialPath(projectId), form)
}

export function deprecateProjectMaterialRequest(projectId: string, materialId: string, version: number) {
  return apiClient.post<ProjectMaterial>(materialPath(projectId, `/${encodeURIComponent(materialId)}/deprecate`), undefined, { query: { version } })
}

export function restoreProjectMaterialRequest(projectId: string, materialId: string, version: number) {
  return apiClient.post<ProjectMaterial>(materialPath(projectId, `/${encodeURIComponent(materialId)}/restore`), undefined, { query: { version } })
}

export async function downloadProjectMaterialRequest(projectId: string, materialId: string) {
  const baseUrl = (import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\/$/, '')
  const path = materialPath(projectId, `/${encodeURIComponent(materialId)}/download`)
  const response = await fetch(`${baseUrl}${path}`, {
    headers: apiClient.getAccessToken() ? { Authorization: `Bearer ${apiClient.getAccessToken()}` } : undefined,
    credentials: 'include',
  })
  if (!response.ok) throw new Error('资料下载失败')
  return {
    blob: await response.blob(),
    filename: response.headers.get('Content-Disposition')?.match(/filename\*=UTF-8''([^;]+)/i)?.[1]
      ? decodeURIComponent(response.headers.get('Content-Disposition')!.match(/filename\*=UTF-8''([^;]+)/i)![1])
      : 'project-material',
  }
}
