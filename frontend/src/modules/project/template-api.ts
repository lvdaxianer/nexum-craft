import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'

const SCENARIO_TEMPLATE_OPTIONS_PATH = '/scenario-templates/options'
const PROMPT_OPTIONS_PATH = '/prompts/options'
const SKILL_OPTIONS_PATH = '/skills'
const REVIEWED_SKILL_STATUS = 'REVIEWED'
const OPTIONS_PAGE = 1
const OPTIONS_PAGE_SIZE = 100

export interface ScenarioTemplateSkillOption { id: string; name: string; version: number }
export interface ScenarioTemplateOption {
  id: string
  name: string
  icon: string
  description: string
  promptId: string
  promptVersion: number
  promptSnapshot: string
  skills: ScenarioTemplateSkillOption[]
  reviewStatus: 'PENDING' | 'APPROVED' | 'REJECTED'
  publicationStatus: 'OFFLINE' | 'PUBLIC'
  enabled: boolean
  lockVersion: number
  available: boolean
  publishedVersion: number
  unavailableReason?: string | null
}

export interface PromptOption {
  id: string
  name: string
  description: string
  tags: string[]
  content: string
  version: number
  reviewStatus: 'PENDING' | 'APPROVED' | 'REJECTED'
  publicationStatus: 'OFFLINE' | 'PUBLIC'
  enabled: boolean
  lockVersion: number
}

export interface SkillOption {
  id: string
  name: string
  description: string
  tags: string[]
  version: number
  fileSize: number
  originalFilename: string
  reviewStatus: 'PENDING' | 'APPROVED' | 'REJECTED'
  publicationStatus: 'OFFLINE' | 'PUBLIC'
  enabled: boolean
  lockVersion: number
}

interface BackendPromptOption extends Omit<PromptOption, 'version'> { currentVersion: number }
interface BackendSkillOption extends Omit<SkillOption, 'tags'> { tags: string }

/**
 * 将后端 Prompt 选项转换为前端模型。
 *
 * @param option - 后端 Prompt 选项
 * @returns 前端 Prompt 选项
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function normalizePrompt(option: BackendPromptOption): PromptOption {
  return { ...option, id: String(option.id), version: option.currentVersion, tags: Array.isArray(option.tags) ? option.tags : [] }
}

/**
 * 解析 Skill 标签 JSON，异常数据降级为空数组。
 *
 * @param rawTags - 后端标签 JSON
 * @returns 标签列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function parseSkillTags(rawTags: string): string[] {
  try {
    const parsed: unknown = JSON.parse(rawTags)
    return Array.isArray(parsed) ? parsed.filter((tag): tag is string => typeof tag === 'string') : []
  } catch {
    return []
  }
}

/**
 * 将后端 Skill 选项转换为前端模型。
 *
 * @param option - 后端 Skill 选项
 * @returns 前端 Skill 选项
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function normalizeSkill(option: BackendSkillOption): SkillOption {
  return { ...option, id: String(option.id), tags: parseSkillTags(option.tags) }
}

/**
 * 查询可用于新建项目的已发布场景模板。
 *
 * @returns 可选场景模板列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function listScenarioTemplateOptionsRequest(): Promise<ScenarioTemplateOption[]> {
  return apiClient.get<ScenarioTemplateOption[]>(SCENARIO_TEMPLATE_OPTIONS_PATH).then((items) => items.map((item) => ({ ...item, id: String(item.id), promptId: String(item.promptId), publishedVersion: Number(item.publishedVersion ?? 0), skills: item.skills.map((skill) => ({ ...skill, id: String(skill.id) })) })))
}

/**
 * 查询可用于新建项目的 Prompt 选项。
 *
 * @returns 可选 Prompt 列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function listPromptOptionsRequest(): Promise<PromptOption[]> {
  return apiClient.get<BackendPromptOption[]>(PROMPT_OPTIONS_PATH).then((items) => items.map(normalizePrompt))
}

/**
 * 查询可用于新建项目的已审核 Skill 选项。
 *
 * @returns 可选 Skill 列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
export function listSkillOptionsRequest(): Promise<SkillOption[]> {
  return apiClient.get<PageResult<BackendSkillOption>>(SKILL_OPTIONS_PATH, { query: { reviewStatus: REVIEWED_SKILL_STATUS, page: OPTIONS_PAGE, pageSize: OPTIONS_PAGE_SIZE } }).then((result) => result.items.map(normalizeSkill))
}
