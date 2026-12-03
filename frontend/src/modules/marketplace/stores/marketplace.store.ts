import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'

export type MarketplaceTab = 'skill' | 'mcp' | 'model'

export interface SkillRecord {
  id: string
  name: string
  description: string
  version: string
  publisher: string
  public: boolean
  referencedProjectIds: string[]
  installs: number
  tags: string[]
}

export interface McpRecord {
  id: string
  name: string
  description: string
  endpoint: string
  authorized: boolean
  scope: string
  tools: number
}

export interface ModelRecord {
  id: string
  name: string
  provider: string
  model: string
  type: ModelType
  contextWindow: number
  capabilities: string[]
  description: string
  enabled: boolean
  isDefault: boolean
}

export type ModelType = 'text-generation' | 'multimodal'

export interface ModelFormValues {
  name: string
  provider: string
  model: string
  type: ModelType
  contextWindow: number
  capabilities: string[]
  description: string
  enabled: boolean
  isDefault: boolean
}

export const MODEL_TYPE_LABELS: Record<ModelType, string> = {
  'text-generation': '文本生成',
  multimodal: '多模态',
}

const MODEL_ID_PREFIX = 'model-'
const MODEL_CONTEXT_MIN = 1

const seedSkills: SkillRecord[] = [
  { id: 'skill-review', name: '代码审查助手', description: '按团队规范检查代码质量、风险和可维护性。', version: 'v1.4.0', publisher: '平台工程组', public: true, referencedProjectIds: ['project-nexum'], installs: 18, tags: ['审查', '质量'] },
  { id: 'skill-spring', name: 'Spring 服务开发', description: '生成 Spring Boot 服务骨架、接口和测试建议。', version: 'v0.9.2', publisher: '后端小组', public: true, referencedProjectIds: ['project-nexum', 'project-payment'], installs: 12, tags: ['Spring', '后端'] },
  { id: 'skill-payment', name: '支付流程探索', description: '面向支付领域探索项目的内部 Skill。', version: 'v0.3.0', publisher: '支付小组', public: false, referencedProjectIds: ['project-payment'], installs: 4, tags: ['内部', '支付'] },
]

const seedMcps: McpRecord[] = [
  { id: 'mcp-git', name: 'Git 仓库服务', description: '读取仓库、分支和提交信息。', endpoint: 'mcp://git.internal', authorized: true, scope: '平台公共', tools: 8 },
  { id: 'mcp-files', name: '工作区文件服务', description: '在分配路径范围内读写文件和资源。', endpoint: 'mcp://workspace-files', authorized: true, scope: '工作区', tools: 12 },
  { id: 'mcp-ci', name: 'CI 检查服务', description: '触发并读取项目质量检查结果。', endpoint: 'mcp://ci.internal', authorized: false, scope: '项目授权', tools: 6 },
]

const seedModels: ModelRecord[] = [
  { id: 'model-nexum', name: 'Nexum Code Pro', provider: '公司统一模型网关', model: 'nexum-code-pro', type: 'text-generation', contextWindow: 131072, capabilities: ['代码生成', '推理'], description: '面向线上 Coding 的公司统一模型。', enabled: true, isDefault: true },
  { id: 'model-reason', name: 'Reasoning Large', provider: '公司统一模型网关', model: 'reasoning-large', type: 'text-generation', contextWindow: 262144, capabilities: ['复杂推理', '代码分析'], description: '适合复杂分析和长上下文任务。', enabled: true, isDefault: false },
  { id: 'model-local', name: '本地快速模型', provider: '私有化推理节点', model: 'craft-small', type: 'multimodal', contextWindow: 32768, capabilities: ['文本输入', '图片输入'], description: '部署在私有化推理节点的快速多模态模型。', enabled: false, isDefault: false },
]

/**
 * 创建模型记录 ID。
 *
 * @returns 新模型的唯一 ID
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function createModelId(): string {
  return `${MODEL_ID_PREFIX}${Date.now()}`
}

/**
 * 规范化模型表单数据。
 *
 * @param values - 模型表单数据
 * @returns 可写入 store 的模型字段
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function normalizeModelValues(values: ModelFormValues): ModelFormValues {
  return {
    ...values,
    name: values.name.trim(),
    provider: values.provider.trim(),
    model: values.model.trim(),
    description: values.description.trim(),
    capabilities: values.capabilities.map((capability) => capability.trim()).filter(Boolean),
  }
}

/**
 * 校验模型字段和模型标识唯一性。
 *
 * @param models - 当前模型列表
 * @param values - 待校验的模型数据
 * @param currentId - 编辑时需要排除的模型 ID
 * @returns 无返回值，校验失败时抛出业务错误
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function validateModelValues(models: ModelRecord[], values: ModelFormValues, currentId?: string): void {
  if (!values.name || !values.provider || !values.model) throw new Error('模型名称、服务来源和模型标识不能为空')
  if (values.contextWindow < MODEL_CONTEXT_MIN) throw new Error('上下文长度必须大于 0')
  if (values.isDefault && !values.enabled) throw new Error('默认模型必须处于启用状态')
  const current = currentId ? models.find((model) => model.id === currentId) : undefined
  if (current?.isDefault && (!values.isDefault || values.type !== current.type)) throw new Error('请先设置新的默认模型')
  const duplicate = models.some((model) => model.id !== currentId && model.model.toLowerCase() === values.model.toLowerCase())
  if (duplicate) throw new Error('模型标识已存在，请更换后重试')
}

export const useMarketplaceStore = defineStore('marketplace', () => {
  const skillState = shallowRef([...seedSkills])
  const mcpState = shallowRef([...seedMcps])
  const modelState = shallowRef([...seedModels])
  const publicSkillCount = computed(() => skillState.value.filter((skill) => skill.public).length)

  function setSkillPublic(id: string, publicValue: boolean) {
    skillState.value = skillState.value.map((skill) => skill.id === id ? { ...skill, public: publicValue } : skill)
  }

  function referenceSkill(id: string, projectId: string) {
    skillState.value = skillState.value.map((skill) => skill.id === id && !skill.referencedProjectIds.includes(projectId)
      ? { ...skill, referencedProjectIds: [...skill.referencedProjectIds, projectId], installs: skill.installs + 1 }
      : skill)
  }

  function setMcpAuthorized(id: string, authorized: boolean) {
    mcpState.value = mcpState.value.map((mcp) => mcp.id === id ? { ...mcp, authorized } : mcp)
  }

  function setModelDefault(id: string) {
    const target = modelState.value.find((model) => model.id === id)
    if (!target) throw new Error('模型不存在')
    if (!target.enabled) throw new Error('请先启用模型后再设置默认')
    modelState.value = modelState.value.map((model) => ({ ...model, isDefault: model.type === target.type ? model.id === id : model.isDefault }))
  }

  function setModelEnabled(id: string, enabled: boolean) {
    const target = modelState.value.find((model) => model.id === id)
    if (!target) throw new Error('模型不存在')
    if (!enabled && target.isDefault) throw new Error('请先设置新的默认模型')
    modelState.value = modelState.value.map((model) => model.id === id ? { ...model, enabled } : model)
  }

  /**
   * 按 ID 查找模型。
   *
   * @param id - 模型 ID
   * @returns 当前模型或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  function findModel(id: string): ModelRecord | undefined {
    return modelState.value.find((model) => model.id === id)
  }

  /**
   * 创建模型。
   *
   * @param values - 模型表单数据
   * @returns 已创建的模型记录
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  function createModel(values: ModelFormValues): ModelRecord {
    const normalized = normalizeModelValues(values)
    validateModelValues(modelState.value, normalized)
    const record: ModelRecord = { id: createModelId(), ...normalized }
    modelState.value = [...modelState.value, record]
    if (record.isDefault) setModelDefault(record.id)
    return record
  }

  /**
   * 更新模型。
   *
   * @param id - 模型 ID
   * @param values - 模型表单数据
   * @returns 更新后的模型记录
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  function updateModel(id: string, values: ModelFormValues): ModelRecord {
    const current = findModel(id)
    if (!current) throw new Error('模型不存在')
    const normalized = normalizeModelValues(values)
    validateModelValues(modelState.value, normalized, id)
    modelState.value = modelState.value.map((model) => model.id === id ? { ...model, ...normalized } : model)
    if (normalized.isDefault) setModelDefault(id)
    return findModel(id) ?? { ...current, ...normalized }
  }

  /**
   * 删除非默认模型。
   *
   * @param id - 模型 ID
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  function removeModel(id: string): void {
    const target = findModel(id)
    if (!target) throw new Error('模型不存在')
    if (target.isDefault) throw new Error('请先设置新的默认模型')
    modelState.value = modelState.value.filter((model) => model.id !== id)
  }

  return { createModel, findModel, mcpState, modelState, publicSkillCount, referenceSkill, removeModel, setMcpAuthorized, setModelDefault, setModelEnabled, setSkillPublic, skillState, updateModel }
})
