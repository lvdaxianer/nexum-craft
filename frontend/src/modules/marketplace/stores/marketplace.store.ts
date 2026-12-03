import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { createModelRequest, deleteModelRequest, listModelsRequest, probeModelRequest, setModelDefaultRequest, setModelEnabledRequest, updateModelRequest } from '../api'
import { modelFixtures } from '@/mock/fixtures/marketplace.fixture'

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
  provider: ModelServiceSource
  accessUrl: string
  apiKeyConfigured?: boolean
  apiKeyMasked?: string
  model: string
  type: ModelType
  contextWindow: number
  capabilities: ModelCapability[]
  description: string
  enabled: boolean
  isDefault: boolean
  probeStatus?: ModelProbeStatus | null
  probeLatencyMs?: number | null
  probeAt?: string | null
  probeMessage?: string | null
  probedCapabilities?: ModelCapability[]
}

export type ModelType = 'text-generation' | 'multimodal'
export type ModelProbeStatus = 'success' | 'auth-failed' | 'model-not-found' | 'unreachable' | 'timeout' | 'unsupported' | 'failed'
export type ModelServiceSource = 'company-gateway' | 'private-inference-node' | 'local-model-service' | 'openai-compatible-gateway'
export type ModelCapability = 'text-input' | 'code-generation' | 'code-completion' | 'code-analysis' | 'reasoning' | 'long-context' | 'image-input' | 'image-understanding' | 'tool-calling' | 'function-calling' | 'streaming'

export interface ModelFormValues {
  name: string
  provider: ModelServiceSource
  accessUrl: string
  apiKey: string
  model: string
  type: ModelType
  contextWindow: number | null
  capabilities: ModelCapability[]
  description: string
  enabled: boolean
  isDefault: boolean
}

export const MODEL_TYPE_LABELS: Record<ModelType, string> = {
  'text-generation': '文本生成',
  multimodal: '多模态',
}

export const MODEL_SERVICE_SOURCE_LABELS: Record<ModelServiceSource, string> = {
  'company-gateway': '公司统一模型网关',
  'private-inference-node': '私有化推理节点',
  'local-model-service': '本地模型服务',
  'openai-compatible-gateway': 'OpenAI 兼容协议网关',
}

export const MODEL_CAPABILITY_LABELS: Record<ModelCapability, string> = {
  'text-input': '文本输入',
  'code-generation': '代码生成',
  'code-completion': '代码补全',
  'code-analysis': '代码分析',
  reasoning: '复杂推理',
  'long-context': '长上下文',
  'image-input': '图片输入',
  'image-understanding': '图片理解',
  'tool-calling': '工具调用',
  'function-calling': '函数调用',
  streaming: '流式输出',
}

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
    provider: values.provider,
    accessUrl: values.accessUrl.trim(),
    apiKey: values.apiKey,
    model: values.model.trim(),
    description: values.description.trim(),
    capabilities: [...values.capabilities],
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
  if (!values.name || !values.provider || !values.accessUrl || !values.model) throw new Error('模型名称、服务来源、访问 URL 和模型标识不能为空')
  if (typeof values.contextWindow !== 'number' || values.contextWindow < MODEL_CONTEXT_MIN) throw new Error('上下文长度必须大于 0')
  if (values.isDefault && !values.enabled) throw new Error('默认模型必须处于启用状态')
  const current = currentId ? models.find((model) => model.id === currentId) : undefined
  if (current?.isDefault && (!values.isDefault || values.type !== current.type)) throw new Error('请先设置新的默认模型')
  const duplicate = models.some((model) => model.id !== currentId && model.model.toLowerCase() === values.model.toLowerCase())
  if (duplicate) throw new Error('模型标识已存在，请更换后重试')
}

export const useMarketplaceStore = defineStore('marketplace', () => {
  const skillState = shallowRef([...seedSkills])
  const mcpState = shallowRef([...seedMcps])
  const modelState = shallowRef<ModelRecord[]>(isHttpApiMode ? [] : [...modelFixtures])
  const modelLoading = shallowRef(false)
  const modelError = shallowRef('')
  let modelRevision = 0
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

  async function loadModels(): Promise<void> {
    const revision = modelRevision
    modelLoading.value = true
    modelError.value = ''
    try {
      const result = await listModelsRequest()
      if (revision === modelRevision) modelState.value = result.items
    } catch (error) {
      modelError.value = error instanceof Error ? error.message : '模型加载失败，请重试。'
    } finally {
      modelLoading.value = false
    }
  }

  async function setModelDefault(id: string): Promise<ModelRecord> {
    const target = modelState.value.find((model) => model.id === id)
    if (!target) throw new Error('模型不存在')
    if (!target.enabled) throw new Error('请先启用模型后再设置默认')
    modelRevision += 1
    const updated = await setModelDefaultRequest(id)
    modelState.value = modelState.value.map((model) => model.type === updated.type ? { ...model, isDefault: model.id === updated.id } : model)
    return updated
  }

  async function setModelEnabled(id: string, enabled: boolean): Promise<ModelRecord> {
    const target = modelState.value.find((model) => model.id === id)
    if (!target) throw new Error('模型不存在')
    if (!enabled && target.isDefault) throw new Error('请先设置新的默认模型')
    modelRevision += 1
    const updated = await setModelEnabledRequest(id, enabled)
    modelState.value = modelState.value.map((model) => model.id === id ? updated : model)
    return updated
  }

  /**
   * 探测模型连接并刷新卡片上的状态与耗时。
   *
   * @param id - 模型 ID
   * @returns 后端返回的探测结果
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  async function probeModel(id: string): Promise<ModelRecord> {
    if (!findModel(id)) throw new Error('模型不存在')
    const probed = await probeModelRequest(id)
    modelState.value = modelState.value.map((model) => model.id === id ? probed : model)
    return probed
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
  async function createModel(values: ModelFormValues): Promise<ModelRecord> {
    const normalized = normalizeModelValues(values)
    validateModelValues(modelState.value, normalized)
    modelRevision += 1
    const record = await createModelRequest(normalized)
    modelState.value = record.isDefault
      ? [...modelState.value.map((model) => model.type === record.type ? { ...model, isDefault: false } : model), record]
      : [...modelState.value, record]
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
  async function updateModel(id: string, values: ModelFormValues): Promise<ModelRecord> {
    const current = findModel(id)
    if (!current) throw new Error('模型不存在')
    const normalized = normalizeModelValues(values)
    validateModelValues(modelState.value, normalized, id)
    modelRevision += 1
    const updated = await updateModelRequest(id, normalized)
    modelState.value = modelState.value.map((model) => model.type === updated.type && updated.isDefault ? { ...model, isDefault: false } : model.id === id ? updated : model)
    return updated
  }

  /**
   * 删除非默认模型。
   *
   * @param id - 模型 ID
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  async function removeModel(id: string): Promise<void> {
    const target = findModel(id)
    if (!target) throw new Error('模型不存在')
    if (target.isDefault) throw new Error('请先设置新的默认模型')
    modelRevision += 1
    await deleteModelRequest(id)
    modelState.value = modelState.value.filter((model) => model.id !== id)
  }

  return { createModel, findModel, loadModels, mcpState, modelError, modelLoading, modelState, probeModel, publicSkillCount, referenceSkill, removeModel, setMcpAuthorized, setModelDefault, setModelEnabled, setSkillPublic, skillState, updateModel }
})
