import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { ModelFormValues, ModelRecord, ModelType } from './stores/marketplace.store'
import type { SkillCurrentVersionInput, SkillEnabledInput, SkillGlobalReferenceInput, SkillListQuery, SkillPublicationInput, SkillResource, SkillReviewInput, SkillUploadInput, SkillVersion, SkillVersionListQuery } from './skill.types'
import type { McpEnabledInput, McpListQuery, McpResource, McpReviewInput } from './mcp.types'

export interface BackendSkillResource extends Omit<SkillResource, 'id' | 'tags'> {
  id: string
  tags: string
}

interface BackendSkillVersion extends Omit<SkillVersion, 'id' | 'skillId'> {
  id: string
  skillId: string
}

interface BackendModelRecord extends Omit<ModelRecord, 'id'> {
  id: string
}

interface BackendMcpResource extends Omit<McpResource, 'id'> {
  id: string
}

interface ModelListQuery {
  keyword?: string
  type?: ModelType
  enabled?: boolean
  page?: number
  pageSize?: number
}

function normalizeModel(model: BackendModelRecord): ModelRecord {
  return { ...model, id: String(model.id) }
}

function normalizePage(response: PageResult<BackendModelRecord>): PageResult<ModelRecord> {
  return { ...response, items: response.items.map(normalizeModel) }
}

function parseTags(tags: string): string[] {
  try {
    const parsed = JSON.parse(tags)
    return Array.isArray(parsed) ? parsed.filter((tag): tag is string => typeof tag === 'string') : []
  } catch {
    return []
  }
}

function normalizeSkill(skill: BackendSkillResource): SkillResource {
  return { ...skill, id: String(skill.id), tags: parseTags(skill.tags), globalReferenced: Boolean(skill.globalReferenced) }
}

function normalizeSkillPage(response: PageResult<BackendSkillResource>): PageResult<SkillResource> {
  return { ...response, items: response.items.map(normalizeSkill) }
}

function normalizeSkillVersion(version: BackendSkillVersion): SkillVersion {
  return { ...version, id: String(version.id), skillId: String(version.skillId) }
}

function normalizeSkillVersionPage(response: PageResult<BackendSkillVersion>): PageResult<SkillVersion> {
  return { ...response, items: response.items.map(normalizeSkillVersion) }
}

function normalizeMcp(resource: BackendMcpResource): McpResource {
  return { ...resource, id: String(resource.id), resourceLockVersion: Number(resource.resourceLockVersion) }
}

function normalizeMcpPage(response: PageResult<BackendMcpResource>): PageResult<McpResource> {
  return { ...response, items: response.items.map(normalizeMcp) }
}

export function listMcpResourcesRequest(query: McpListQuery = {}): Promise<PageResult<McpResource>> {
  return apiClient.get<PageResult<BackendMcpResource>>('/mcps', {
    query: { status: query.status, keyword: query.keyword, page: query.page ?? 1, pageSize: query.pageSize ?? 20 },
  }).then(normalizeMcpPage)
}

export function uploadMcpResourceRequest(file: File): Promise<McpResource> {
  const form = new FormData()
  form.set('file', file)
  return apiClient.post<BackendMcpResource, FormData>('/mcps', form).then(normalizeMcp)
}

export function reviewMcpResourceRequest(id: string, input: McpReviewInput): Promise<McpResource> {
  return apiClient.post<BackendMcpResource, McpReviewInput>(`/mcps/${encodeURIComponent(id)}/review`, input).then(normalizeMcp)
}

export function setMcpResourceEnabledRequest(id: string, input: McpEnabledInput): Promise<McpResource> {
  return apiClient.post<BackendMcpResource, McpEnabledInput>(`/mcps/${encodeURIComponent(id)}/enabled`, input).then(normalizeMcp)
}

export function deleteMcpResourceRequest(id: string, resourceLockVersion: number): Promise<null> {
  return apiClient.delete<null>(`/mcps/${encodeURIComponent(id)}`, { query: { resourceLockVersion } })
}

export function listSkillResourcesRequest(query: SkillListQuery = {}): Promise<PageResult<SkillResource>> {
  return apiClient.get<PageResult<BackendSkillResource>>('/skills', {
    query: { reviewStatus: query.reviewStatus ?? 'REVIEWED', keyword: query.keyword, page: query.page ?? 1, pageSize: query.pageSize ?? 20 },
  }).then(normalizeSkillPage)
}

type BackendSkillUploadResponse = BackendSkillResource | BackendSkillResource[] | { skills?: BackendSkillResource[] }

/**
 * 将批量上传响应规范化为 SkillResource 列表。
 *
 * 新契约为 `{ skills: [...] }`；为兼容旧后端，单个资源对象或裸数组也会归一为列表。
 */
function normalizeSkillUploadResponse(response: BackendSkillUploadResponse): SkillResource[] {
  if (Array.isArray(response)) return response.map(normalizeSkill)
  const batch = (response as { skills?: BackendSkillResource[] }).skills
  if (Array.isArray(batch)) return batch.map(normalizeSkill)
  return [normalizeSkill(response as BackendSkillResource)]
}

export function uploadSkillResourceRequest(input: SkillUploadInput): Promise<SkillResource[]> {
  const form = new FormData()
  form.set('file', input.file)
  return apiClient.post<BackendSkillUploadResponse, FormData>('/skills', form).then(normalizeSkillUploadResponse)
}

/** 查询当前用户的个人 Skill 库。 */
export function listPersonalSkillsRequest(): Promise<SkillResource[]> {
  return apiClient.get<BackendSkillResource[]>('/skills/mine').then((items) => items.map(normalizeSkill))
}

/** 上传个人 Skill；服务端沿用广场 ZIP 校验但直接可用。 */
export function uploadPersonalSkillResourceRequest(input: SkillUploadInput): Promise<SkillResource[]> {
  const form = new FormData()
  form.set('file', input.file)
  return apiClient.post<BackendSkillUploadResponse, FormData>('/skills/mine', form).then(normalizeSkillUploadResponse)
}

/** 将公共 Skill 加入当前用户的个人库。 */
export function addSkillToPersonalLibraryRequest(id: string): Promise<void> {
  return apiClient.put<null, undefined>(`/skills/mine/${encodeURIComponent(id)}`, undefined).then(() => undefined)
}

/** 从当前用户的个人库移除公共 Skill。 */
export function removeSkillFromPersonalLibraryRequest(id: string): Promise<void> {
  return apiClient.delete<null>(`/skills/mine/${encodeURIComponent(id)}`).then(() => undefined)
}

export function reviewSkillResourceRequest(id: string, input: SkillReviewInput): Promise<SkillResource> {
  return apiClient.post<BackendSkillResource, SkillReviewInput>(`/skills/${id}/review`, input).then(normalizeSkill)
}

export function reviewSkillVersionRequest(id: string, version: number, input: SkillReviewInput): Promise<SkillVersion> {
  return apiClient.post<BackendSkillVersion, SkillReviewInput>(`/skills/${id}/versions/${version}/review`, input).then(normalizeSkillVersion)
}

export function listSkillVersionsRequest(id: string, query: SkillVersionListQuery = {}): Promise<PageResult<SkillVersion>> {
  return apiClient.get<PageResult<BackendSkillVersion>>(`/skills/${id}/versions`, {
    query: { page: query.page ?? 1, pageSize: query.pageSize ?? 20 },
  }).then(normalizeSkillVersionPage)
}

export function setCurrentSkillVersionRequest(id: string, version: number, input: SkillCurrentVersionInput): Promise<SkillResource> {
  return apiClient.post<BackendSkillResource, SkillCurrentVersionInput>(`/skills/${id}/versions/${version}/current`, input).then(normalizeSkill)
}

export function getSkillVersionContentUrl(id: string, version: number): string {
  const baseUrl = import.meta.env.VITE_API_BASE_URL || '/api/v1'
  return `${baseUrl.replace(/\/$/, '')}/skills/${encodeURIComponent(id)}/versions/${version}/content`
}

export function setSkillResourceEnabledRequest(id: string, input: SkillEnabledInput): Promise<SkillResource> {
  return apiClient.post<BackendSkillResource, SkillEnabledInput>(`/skills/${id}/enabled`, input).then(normalizeSkill)
}

export function setSkillResourcePublicationRequest(id: string, input: SkillPublicationInput): Promise<SkillResource> {
  return apiClient.post<BackendSkillResource, SkillPublicationInput>(`/skills/${id}/publication`, input).then(normalizeSkill)
}

/**
 * 将当前 Skill 注册到 Runtime Global Registry。
 *
 * @param id Skill 资源标识
 * @param input 资源锁版本
 * @returns 更新后的 Skill 资源
 */
export function referenceGlobalSkillResourceRequest(id: string, input: SkillGlobalReferenceInput): Promise<SkillResource> {
  return apiClient.post<BackendSkillResource, SkillGlobalReferenceInput>(`/skills/${id}/global`, input).then(normalizeSkill)
}

/**
 * 取消 Skill 的 Runtime Global Registry 引用。
 *
 * @param id Skill 资源标识
 * @param version 资源锁版本
 * @returns 更新后的 Skill 资源
 */
export function cancelGlobalSkillResourceRequest(id: string, version: number): Promise<SkillResource> {
  return apiClient.delete<BackendSkillResource>(`/skills/${id}/global`, { query: { version } }).then(normalizeSkill)
}

export function deleteSkillResourceRequest(id: string, version: number): Promise<null> {
  return apiClient.delete<null>(`/skills/${id}`, { query: { version } })
}

/**
 * 查询平台模型目录。
 *
 * @param query 查询条件
 * @return 模型分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function listModelsRequest(query: ModelListQuery = {}): Promise<PageResult<ModelRecord>> {
  return apiClient.get<PageResult<BackendModelRecord>>('/models', {
    query: { ...query, page: query.page ?? 1, pageSize: query.pageSize ?? 100 },
  }).then(normalizePage)
}

/**
 * 创建平台模型。
 *
 * @param input 模型表单数据
 * @return 创建后的模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function createModelRequest(input: ModelFormValues): Promise<ModelRecord> {
  return apiClient.post<BackendModelRecord, ModelFormValues>('/models', input).then(normalizeModel)
}

/**
 * 更新平台模型。
 *
 * @param id 模型标识
 * @param input 模型表单数据
 * @return 更新后的模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function updateModelRequest(id: string, input: ModelFormValues): Promise<ModelRecord> {
  return apiClient.put<BackendModelRecord, ModelFormValues>(`/models/${id}`, input).then(normalizeModel)
}

/**
 * 删除平台模型。
 *
 * @param id 模型标识
 * @return 删除完成 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function deleteModelRequest(id: string): Promise<null> {
  return apiClient.delete<null>(`/models/${id}`)
}

/**
 * 更新模型启用状态。
 *
 * @param id 模型标识
 * @param enabled 是否启用
 * @return 更新后的模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function setModelEnabledRequest(id: string, enabled: boolean): Promise<ModelRecord> {
  return apiClient.post<BackendModelRecord, { enabled: boolean }>(`/models/${id}/enabled`, { enabled }).then(normalizeModel)
}

/**
 * 探测模型连接，并返回后端实测耗时。
 *
 * @param id 模型标识
 * @return 探测后的模型记录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function probeModelRequest(id: string): Promise<ModelRecord> {
  return apiClient.post<BackendModelRecord>(`/models/${id}/probe`).then(normalizeModel)
}
