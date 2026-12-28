import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import {
  listPromptOptionsRequest,
  listSkillOptionsRequest,
  type PromptOption,
  type SkillOption,
} from '@/modules/project/template-api'
import type {
  ScenarioTemplateFormInput,
  ScenarioTemplateLifecycleInput,
  ScenarioTemplateResource,
  ScenarioTemplateReviewInput,
  ScenarioTemplateVersionDetail,
  ScenarioTemplateVersionListQuery,
  ScenarioTemplateVersionSkillSnapshot,
  ScenarioTemplateVersionSummary,
} from './scenario-template.types'

interface BackendScenarioTemplateSkill extends Omit<ScenarioTemplateResource['skills'][number], 'id'> {
  id: string | number
}

interface BackendScenarioTemplate extends Omit<ScenarioTemplateResource, 'id' | 'promptId' | 'skills'> {
  id: string | number
  promptId: string | number
  skills: BackendScenarioTemplateSkill[]
}

interface ScenarioTemplateUpdateInput extends ScenarioTemplateFormInput {
  lockVersion: number
}

export interface ScenarioTemplateListQuery {
  page?: number
  pageSize?: number
}

type BackendScenarioTemplateCard = Omit<BackendScenarioTemplate, 'promptSnapshot' | 'skills'> & {
  skillCount: number
}

type BackendPageResult<TItem> = PageResult<TItem> | TItem[]

interface BackendScenarioTemplateVersionSkillSnapshot extends Omit<ScenarioTemplateVersionSkillSnapshot, 'skillId'> {
  skillId: string | number
}

interface BackendScenarioTemplateVersionSummary extends ScenarioTemplateVersionSummary {}

interface BackendScenarioTemplateVersionDetail extends Omit<ScenarioTemplateVersionDetail, 'promptId' | 'promptVersionId' | 'skills'> {
  promptId: string | number
  promptVersionId: string | number
  skills: BackendScenarioTemplateVersionSkillSnapshot[]
}

function normalizeTemplate(template: BackendScenarioTemplate): ScenarioTemplateResource {
  return {
    ...template,
    id: String(template.id),
    promptId: String(template.promptId),
    publishedVersion: Number(template.publishedVersion ?? 0),
    skills: (template.skills ?? []).map((skill) => ({ ...skill, id: String(skill.id) })),
  }
}

function normalizeVersionSummary(version: BackendScenarioTemplateVersionSummary): ScenarioTemplateVersionSummary {
  return { ...version }
}

function normalizeVersionDetail(version: BackendScenarioTemplateVersionDetail): ScenarioTemplateVersionDetail {
  return {
    ...version,
    promptId: String(version.promptId),
    promptVersionId: String(version.promptVersionId),
    skills: (version.skills ?? []).map((skill) => ({ ...skill, skillId: String(skill.skillId) })),
  }
}

/**
 * 兼容旧版列表接口直接返回数组的响应，同时严格保留分页响应字段。
 *
 * @param result 后端分页响应或旧版数组响应
 * @param normalizeItem 数据项归一化函数
 * @param page 请求页码
 * @param pageSize 请求页大小
 * @param resourceName 资源名称
 * @return 前端统一分页结果
 * @throws Error 当响应既不是数组也不是有效分页结果时抛出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function normalizePageResult<TBackend, TFrontend>(
  result: BackendPageResult<TBackend>,
  normalizeItem: (item: TBackend) => TFrontend,
  page: number,
  pageSize: number,
  resourceName: string,
): PageResult<TFrontend> {
  if (Array.isArray(result)) {
    const items = result.map(normalizeItem)
    return {
      items,
      page,
      pageSize,
      total: items.length,
      totalPages: items.length > 0 ? 1 : 0,
    }
  }
  if (!Array.isArray(result.items)) throw new Error(`${resourceName}列表响应结构无效`)
  return { ...result, items: result.items.map(normalizeItem) }
}

/**
 * 查询平台场景模板管理列表。
 *
 * @return 场景模板列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function listScenarioTemplatesRequest(query: ScenarioTemplateListQuery = {}): Promise<PageResult<ScenarioTemplateResource>> {
  const page = query.page ?? 1
  const pageSize = query.pageSize ?? 20
  return apiClient.get<BackendPageResult<BackendScenarioTemplateCard>>('/scenario-templates', {
    query: { page, pageSize },
  }).then((result) => normalizePageResult(result,
    (template) => {
      const legacy = template as BackendScenarioTemplate & Partial<BackendScenarioTemplateCard>
      return normalizeTemplate({
        ...template,
        promptSnapshot: legacy.promptSnapshot ?? '',
        skills: legacy.skills ?? [],
      })
    },
    page, pageSize, '场景模板'))
}

export function getScenarioTemplateRequest(id: string): Promise<ScenarioTemplateResource> {
  return apiClient.get<BackendScenarioTemplate>(`/scenario-templates/${encodeURIComponent(id)}`).then(normalizeTemplate)
}

export function listScenarioTemplateVersionsRequest(id: string, query: ScenarioTemplateVersionListQuery = {}): Promise<PageResult<ScenarioTemplateVersionSummary>> {
  const page = query.page ?? 1
  const pageSize = query.pageSize ?? 20
  return apiClient.get<BackendPageResult<BackendScenarioTemplateVersionSummary>>(`/scenario-templates/${encodeURIComponent(id)}/versions`, {
    query: { page, pageSize },
  }).then((result) => normalizePageResult(result, normalizeVersionSummary, page, pageSize, '场景模板版本'))
}

export function getScenarioTemplateVersionRequest(id: string, version: number): Promise<ScenarioTemplateVersionDetail> {
  return apiClient.get<BackendScenarioTemplateVersionDetail>(`/scenario-templates/${encodeURIComponent(id)}/versions/${version}`).then(normalizeVersionDetail)
}

/**
 * 创建场景模板草稿。
 *
 * @param input 模板草稿
 * @return 创建后的模板
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function createScenarioTemplateRequest(input: ScenarioTemplateFormInput): Promise<ScenarioTemplateResource> {
  return apiClient.post<BackendScenarioTemplate, ScenarioTemplateFormInput>('/scenario-templates', input).then(normalizeTemplate)
}

/**
 * 更新场景模板草稿。
 *
 * @param id 模板标识
 * @param input 模板草稿和并发版本
 * @return 更新后的模板
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function updateScenarioTemplateRequest(id: string, input: ScenarioTemplateUpdateInput): Promise<ScenarioTemplateResource> {
  return apiClient.put<BackendScenarioTemplate, ScenarioTemplateUpdateInput>(`/scenario-templates/${encodeURIComponent(id)}`, input).then(normalizeTemplate)
}

/**
 * 审核场景模板。
 *
 * @param id 模板标识
 * @param input 审核决策
 * @return 审核后的模板
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function reviewScenarioTemplateRequest(id: string, input: ScenarioTemplateReviewInput): Promise<ScenarioTemplateResource> {
  return apiClient.post<BackendScenarioTemplate, ScenarioTemplateReviewInput>(`/scenario-templates/${encodeURIComponent(id)}/review`, input).then(normalizeTemplate)
}

/**
 * 启用或停用场景模板。
 *
 * @param id 模板标识
 * @param input 生命周期状态
 * @return 更新后的模板
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function setScenarioTemplateEnabledRequest(id: string, input: ScenarioTemplateLifecycleInput): Promise<ScenarioTemplateResource> {
  return apiClient.post<BackendScenarioTemplate, ScenarioTemplateLifecycleInput>(`/scenario-templates/${encodeURIComponent(id)}/enabled`, input).then(normalizeTemplate)
}

/**
 * 发布或下架场景模板。
 *
 * @param id 模板标识
 * @param input 发布状态
 * @return 更新后的模板
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function setScenarioTemplatePublicationRequest(id: string, input: ScenarioTemplateLifecycleInput): Promise<ScenarioTemplateResource> {
  return apiClient.post<BackendScenarioTemplate, ScenarioTemplateLifecycleInput>(`/scenario-templates/${encodeURIComponent(id)}/publication`, input).then(normalizeTemplate)
}

/**
 * 逻辑删除场景模板。
 *
 * @param id 模板标识
 * @param lockVersion 并发版本
 * @return 删除完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function deleteScenarioTemplateRequest(id: string, lockVersion: number): Promise<null> {
  return apiClient.delete<null>(`/scenario-templates/${encodeURIComponent(id)}`, { query: { lockVersion } })
}

/**
 * 查询模板草稿表单需要的 Prompt 与 Skill 选项。
 *
 * @return 可选源资源
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function listScenarioTemplateFormOptionsRequest(): Promise<{ prompts: PromptOption[]; skills: SkillOption[] }> {
  return Promise.all([listPromptOptionsRequest(), listSkillOptionsRequest()]).then(([prompts, skills]) => ({ prompts, skills }))
}
